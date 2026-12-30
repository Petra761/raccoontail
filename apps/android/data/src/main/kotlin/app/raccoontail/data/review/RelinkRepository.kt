package app.raccoontail.data.review

import androidx.room.withTransaction
import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookDetailsResult
import app.raccoontail.data.book.BookFinder
import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.folders.FolderFilesRepository
import javax.inject.Inject
import kotlin.time.Clock

/** Qué pasó con el archivo que se eligió para un tomo al que le falta el suyo. */
sealed interface RelinkResult {
    /** Era del tomo: ya se puede leer, donde se quedó. */
    data object Linked : RelinkResult

    /**
     * No es ninguno de los que tenía. No se usa sin preguntar.
     *
     * @property progression por dónde seguiría, o `null` si no se había empezado.
     * @property bookmarkCount los marcadores que se quedan con el archivo que falta.
     */
    data class OtherFile(
        val uri: String,
        val fileName: String,
        val progression: Double?,
        val bookmarkCount: Int
    ) : RelinkResult

    /** Ya es de otro tomo. [seriesTitle] y [volumeNumber] dicen de cuál. */
    data class OfOtherVolume(val seriesTitle: String, val volumeNumber: Double?) : RelinkResult

    /** No se puede abrir como libro. */
    data object NotABook : RelinkResult
}

/** Da a un tomo cuyo archivo no se encuentra el que elija el usuario. */
class RelinkRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val fingerprinter: FileFingerprinter,
    private val finder: BookFinder,
    private val reader: BookDetailsReader,
    private val looseFiles: LooseFiles,
    private val folderFiles: FolderFilesRepository,
    private val sameProgress: SameProgress,
    private val clock: Clock
) {
    private val files = database.bookFileDao()
    private val series = database.seriesDao()
    private val progress = database.readingProgressDao()

    /** Enlaza [uri] si es un archivo de ese tomo. Si no, dice qué es y no cambia nada. */
    suspend fun relink(volumeId: Long, uri: String): RelinkResult {
        val fingerprint = fingerprinter.fingerprint(uri) ?: return RelinkResult.NotABook
        val ofVolume = files.ofVolume(volumeId)
        if (ofVolume.any { it.fingerprint == fingerprint }) {
            finder.find(uri)
            // Si ya había otra copia en una carpeta, quedan en un solo registro.
            folderFiles.joinTwins()
            return RelinkResult.Linked
        }

        val otherVolume = files.withFingerprint(fingerprint)?.volumeId?.let { series.volume(it) }
        if (otherVolume != null) {
            return RelinkResult.OfOtherVolume(
                seriesTitle = series.title(otherVolume.seriesId).orEmpty(),
                volumeNumber = otherVolume.number
            )
        }
        if (reader.read(uri) !is BookDetailsResult.Read) return RelinkResult.NotABook
        return RelinkResult.OtherFile(
            uri = uri,
            fileName = looseFiles.nameOf(uri),
            progression = progress.latestOfVolume(volumeId)?.progression,
            bookmarkCount = database.bookmarkDao().countOfVolume(volumeId)
        )
    }

    /**
     * Agrega [uri] al tomo, en el mismo porcentaje. El que falta se queda con sus marcadores,
     * por si vuelve. Devuelve `false`, sin cambiar el tomo, si ya no se puede abrir.
     */
    suspend fun useOtherFile(volumeId: Long, uri: String): Boolean {
        val details = (reader.read(uri) as? BookDetailsResult.Read)?.details ?: return false
        // Quizá se conocía por otra dirección, y espera en la revisión.
        finder.find(uri)
        val file = looseFiles.findOrAdd(uri)
        looseFiles.updateDetails(uri)
        val moved = progress.latestOfVolume(volumeId)?.let { sameProgress.inFile(file, it) }

        return database.withTransaction {
            if (series.volume(volumeId) == null) return@withTransaction false
            val row = files.byId(file.id) ?: return@withTransaction false
            files.update(
                row.copy(
                    volumeId = volumeId,
                    presence = FilePresence.PRESENT,
                    missingSince = null,
                    ignoredReason = null,
                    ignoredAt = null,
                    language = row.language ?: details.language,
                    embeddedTitle = row.embeddedTitle ?: details.title,
                    embeddedAuthor = row.embeddedAuthor ?: details.author,
                    embeddedSeries = row.embeddedSeries ?: details.series,
                    embeddedVolumeNumber = row.embeddedVolumeNumber ?: details.volumeNumber
                )
            )
            database.reviewDao().markApproved(row.id, clock.now())
            if (moved != null) {
                progress.save(moved)
                series.updateLastReadFile(volumeId, row.id)
            }
            true
        }
    }
}
