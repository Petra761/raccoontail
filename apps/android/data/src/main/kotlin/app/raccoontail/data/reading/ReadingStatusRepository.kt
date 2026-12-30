package app.raccoontail.data.reading

import androidx.room.withTransaction
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.advancedTo
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant

/** Lectura activa con la que un tomo cuenta como empezado. Abrirlo para ojearlo no basta. */
private val STARTED_AFTER = 2.minutes

/** Desde qué avance se da por leído el tomo anterior: lo que queda suelen ser los créditos. */
private const val ALMOST_FINISHED = 0.9

/** Los tomos que cambiaron de estado, como estaban antes, para poder deshacerlo. */
class StatusChange internal constructor(internal val before: List<VolumeBefore>) {
    val count: Int get() = before.size
    val isEmpty: Boolean get() = before.isEmpty()
}

/** @property readingTimes el tiempo contado de cada archivo, si el cambio lo puso a cero. */
internal class VolumeBefore(
    val id: Long,
    val status: ReadingStatus,
    val setManually: Boolean,
    val changedAt: Instant?,
    val readingTimes: Map<Long, Long>
)

/**
 * El estado de cada tomo: lo que avanza solo al leer y lo que elige el usuario. Todo va en
 * transacciones: la voz y el lector pueden escribir a la vez.
 */
class ReadingStatusRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val clock: Clock
) {
    private val volumes = database.seriesDao()
    private val progress = database.readingProgressDao()

    /**
     * Suma [time] a lo leído de [bookUri]. A los dos minutos su tomo pasa a leyendo, y el
     * anterior, si casi estaba terminado, a terminado. Hay que haber guardado antes su posición.
     */
    suspend fun addActiveReading(bookUri: String, time: Duration) = database.withTransaction {
        val file = database.bookFileDao().byUri(bookUri) ?: return@withTransaction
        val volume = file.volumeId?.let { volumes.volume(it) }
        val needed = STARTED_AFTER.inWholeMilliseconds
        val counted =
            if (volume == null) {
                progress.byFile(file.id)?.activeReadingMs ?: 0
            } else {
                progress.activeReadingOfVolume(volume.id)
            }
        // Pasados los dos minutos ya no hace falta contar más.
        if (counted < needed) progress.addActiveReading(file.id, time.inWholeMilliseconds)
        if (volume == null || counted + time.inWholeMilliseconds < needed) return@withTransaction

        advance(volume, ReadingStatus.READING)
        finishPrevious(volume)
    }

    /** Se llegó al final de [bookUri]. Un tomo sin empezar no cambia: solo se ojeó. */
    suspend fun finishReading(bookUri: String) = database.withTransaction {
        val volumeId = database.bookFileDao().byUri(bookUri)?.volumeId
        val volume = volumeId?.let { volumes.volume(it) } ?: return@withTransaction
        if (volume.readingStatus == ReadingStatus.READING) advance(volume, ReadingStatus.FINISHED)
    }

    /** Estado que elige el usuario. Con pendiente, el tiempo leído vuelve a cero. */
    suspend fun setStatus(volumeId: Long, status: ReadingStatus): StatusChange =
        change(listOfNotNull(volumes.volume(volumeId)), status)

    /** Termina este tomo y los de número menor. */
    suspend fun finishUpTo(volumeId: Long): StatusChange {
        val last = volumes.volume(volumeId) ?: return StatusChange(emptyList())
        val number = last.number ?: return change(listOf(last), ReadingStatus.FINISHED)
        val upToLast =
            volumes.volumesOf(last.seriesId).filter { it.number != null && it.number <= number }
        return change(upToLast, ReadingStatus.FINISHED)
    }

    suspend fun finishSeries(seriesId: Long): StatusChange =
        change(volumes.volumesOf(seriesId), ReadingStatus.FINISHED)

    /** Devuelve los estados. La página de cada libro no se toca: pudo avanzar mientras tanto. */
    suspend fun undo(change: StatusChange) = database.withTransaction {
        for (volume in change.before) {
            volumes.updateStatus(
                volume.id,
                volume.status,
                volume.setManually,
                volume.changedAt
            )
            volume.readingTimes.forEach { (fileId, time) ->
                progress.setActiveReading(fileId, time)
            }
        }
    }

    private suspend fun change(all: List<VolumeEntity>, status: ReadingStatus): StatusChange =
        database.withTransaction {
            val before =
                all.filter { it.readingStatus != status }.map { volume ->
                    val times =
                        if (status == ReadingStatus.PENDING) {
                            progress.ofVolume(volume.id).associate {
                                it.fileId to it.activeReadingMs
                            }
                        } else {
                            emptyMap()
                        }
                    times.keys.forEach { progress.setActiveReading(it, 0) }
                    volumes.updateStatus(volume.id, status, manually = true, clock.now())
                    VolumeBefore(
                        volume.id,
                        volume.readingStatus,
                        volume.statusSetManually,
                        volume.statusChangedAt,
                        times
                    )
                }
            StatusChange(before)
        }

    /** Cambio que hace la app sola: solo avanza (ver [advancedTo]). */
    private suspend fun advance(volume: VolumeEntity, status: ReadingStatus) {
        val advanced = volume.readingStatus.advancedTo(status)
        if (advanced != volume.readingStatus) {
            volumes.updateStatus(volume.id, advanced, manually = false, clock.now())
        }
    }

    /** Si el usuario puso el anterior en lectura a mano, no se toca: querrá acabarlo. */
    private suspend fun finishPrevious(volume: VolumeEntity) {
        val number = volume.number ?: return
        val previous =
            volumes
                .volumesOf(volume.seriesId)
                .filter { it.number != null && it.number < number }
                .maxByOrNull { checkNotNull(it.number) }
                ?: return
        if (previous.statusSetManually) return
        val progression = previous.lastReadFileId?.let { progress.byFile(it) }?.progression ?: 0.0
        if (previous.readingStatus == ReadingStatus.READING && progression > ALMOST_FINISHED) {
            advance(previous, ReadingStatus.FINISHED)
        }
    }
}
