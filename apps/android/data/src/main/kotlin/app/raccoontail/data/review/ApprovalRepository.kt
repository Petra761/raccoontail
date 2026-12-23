package app.raccoontail.data.review

import androidx.core.net.toUri
import androidx.room.withTransaction
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.SeriesTitleEntity
import app.raccoontail.data.database.TitleType
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.series.toShelfSeries
import app.raccoontail.domain.KnownTitle
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesByTitle
import app.raccoontail.domain.advancedTo
import app.raccoontail.domain.recognizeBook
import app.raccoontail.domain.titleKey
import javax.inject.Inject
import kotlin.time.Clock
import org.readium.r2.shared.publication.services.locateProgression

/** Desde qué avance un libro cuenta como empezado: abrirlo para ver cuál es no basta. */
private const val STARTED_FROM = 0.02

/** Lo que cambió al aprobar, para poder deshacerlo. */
class Approval internal constructor(
    val fileIds: List<Long>,
    internal val newSeriesIds: List<Long> = emptyList(),
    internal val newVolumeIds: List<Long> = emptyList(),
    internal val newTitleIds: List<Long> = emptyList(),
    /** Cómo estaba el tomo al que se agregó el archivo. */
    internal val volumeBefore: VolumeEntity? = null
)

/** Pasa libros de la revisión al estante. */
class ApprovalRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val opener: BookOpener,
    private val clock: Clock
) {
    private val files = database.bookFileDao()
    private val review = database.reviewDao()
    private val series = database.seriesDao()
    private val progress = database.readingProgressDao()

    /**
     * Aprueba esos libros. Cada uno entra en la serie que tenga su título o crea una. Si su
     * tomo ya está en el estante se queda en la revisión: ahí se elige entre agregarlo y
     * reemplazar el que hay.
     */
    suspend fun approve(fileIds: List<Long>): Approval = database.withTransaction {
        val pending = review.pending().associateBy { it.fileId }
        val approved = mutableListOf<Long>()
        val newSeriesIds = mutableListOf<Long>()
        val newVolumeIds = mutableListOf<Long>()
        val newTitleIds = mutableListOf<Long>()

        for (book in fileIds.mapNotNull(pending::get)) {
            val seriesId =
                SeriesByTitle(series.shelf().map { it.toShelfSeries() })[book.title]?.id
                    ?: createSeries(book).also { newSeriesIds += it }

            val volume = series.volume(seriesId, book.volumeNumber)
            if (volume != null && series.fileCount(volume.id) > 0) continue
            val volumeId =
                volume?.id ?: createVolume(seriesId, book).also { newVolumeIds += it }

            newTitleIds += addTitles(seriesId, book)
            place(book.fileId, volumeId)
            approved += book.fileId
        }
        Approval(approved, newSeriesIds, newVolumeIds, newTitleIds)
    }

    /** Suma el archivo a un tomo que ya está en el estante. */
    suspend fun addToVolume(fileId: Long, volumeId: Long): Approval = database.withTransaction {
        val book = review.pending().find { it.fileId == fileId }
        val volume = series.volume(volumeId)
        if (book == null || volume == null) return@withTransaction Approval(emptyList())

        val newTitleIds = addTitles(volume.seriesId, book)
        place(fileId, volumeId)
        Approval(listOf(fileId), newTitleIds = newTitleIds, volumeBefore = volume)
    }

    /** Devuelve a la revisión lo aprobado. Lo que entró después en esas series se queda. */
    suspend fun undo(approval: Approval) = database.withTransaction {
        for (fileId in approval.fileIds) {
            files.updateVolume(fileId, volumeId = null)
            review.updateStatus(fileId, ReviewStatus.READY, clock.now())
        }
        approval.volumeBefore?.let { series.update(it) }
        series.deleteTitles(approval.newTitleIds)
        series.deleteEmptyVolumes(approval.newVolumeIds)
        series.deleteEmptySeries(approval.newSeriesIds)
    }

    /**
     * Pone el archivo [fileId] en el tomo en lugar de [currentFileId], que pasa a ignorados
     * con sus marcadores. La lectura sigue en el mismo porcentaje. Devuelve `false`, sin
     * cambiar nada, si el archivo nuevo no se puede abrir o ya no está en revisión.
     */
    suspend fun replace(fileId: Long, currentFileId: Long, volumeId: Long): Boolean {
        val currentProgress = progress.byFile(currentFileId)
        val newProgress =
            currentProgress?.let { (progressIn(fileId, it) ?: return false) }

        return database.withTransaction {
            val before = series.volume(volumeId) ?: return@withTransaction false
            val book =
                review.pending().find { it.fileId == fileId } ?: return@withTransaction false
            addTitles(before.seriesId, book)
            newProgress?.let { progress.save(it) }

            files.updateVolume(currentFileId, volumeId = null)
            files.updateIgnored(currentFileId, IgnoreReason.REPLACED, clock.now())
            review.updateStatus(currentFileId, ReviewStatus.IGNORED, clock.now())

            place(fileId, volumeId)
            // Reemplazar conserva el estado del tomo.
            val lastRead = before.lastReadFileId
            series.update(
                before.copy(
                    lastReadFileId =
                        if (lastRead == null || lastRead == currentFileId) {
                            fileId.takeIf { newProgress != null }
                        } else {
                            lastRead
                        }
                )
            )
            true
        }
    }

    /** El mismo avance que [current], en el archivo [fileId]. Es `null` si no se abre. */
    private suspend fun progressIn(
        fileId: Long,
        current: ReadingProgressEntity
    ): ReadingProgressEntity? {
        val uri = files.byId(fileId)?.documentUri ?: return null
        val opened = opener.open(uri.toUri()) as? OpenBookResult.Opened ?: return null
        val locator =
            try {
                opened.publication.locateProgression(current.progression)
            } finally {
                opened.publication.close()
            } ?: return null
        return current.copy(
            fileId = fileId,
            locatorJson = locator.toJSON().toString(),
            // Era una página del otro archivo.
            returnLocatorJson = null
        )
    }

    private suspend fun createSeries(book: PendingBook): Long {
        val id =
            series.insert(
                SeriesEntity(kind = book.kind, primaryTitle = book.title, createdAt = clock.now())
            )
        book.author?.let { author ->
            series.insertAuthor(author)
            series.linkAuthor(id, author)
        }
        return id
    }

    private suspend fun createVolume(seriesId: Long, book: PendingBook): Long = series.insert(
        VolumeEntity(
            seriesId = seriesId,
            number = book.volumeNumber,
            coverPath = book.coverPath,
            coverSource = book.coverPath?.let { CoverSource.FILE },
            createdAt = clock.now()
        )
    )

    /**
     * Guarda los títulos del libro que la serie aún no tiene. Gracias a ellos, el próximo
     * tomo la encuentra aunque venga con otro nombre. Devuelve los que añadió.
     */
    private suspend fun addTitles(seriesId: Long, book: PendingBook): List<Long> {
        val file = files.byId(book.fileId) ?: return emptyList()
        val recognized = recognizeBook(file.clues())
        val known = series.shelf().first { it.series.id == seriesId }
        val knownKeys = (known.otherTitles + known.series.primaryTitle).map(::titleKey)

        // El título que traía el archivo, por si el usuario lo corrigió.
        val inside = KnownTitle(recognized.title, isFileName = false)
        val new =
            (listOf(KnownTitle(book.title, isFileName = false), inside) + recognized.otherTitles)
                .distinctBy { titleKey(it.title) }
                .filter { titleKey(it.title) !in knownKeys }
        return series.insertTitles(
            new.map {
                SeriesTitleEntity(
                    seriesId = seriesId,
                    title = it.title,
                    titleType = if (it.isFileName) TitleType.FILE_NAME else TitleType.OTHER
                )
            }
        )
    }

    /** Deja el archivo en el tomo y lleva al tomo lo que ya se había leído de él. */
    private suspend fun place(fileId: Long, volumeId: Long) {
        files.updateVolume(fileId, volumeId)
        review.markApproved(fileId, clock.now())

        val read = progress.byFile(fileId) ?: return
        val volume = checkNotNull(series.volume(volumeId))
        val lastRead = volume.lastReadFileId?.let { progress.byFile(it) }
        val isLatest = lastRead == null || read.updatedAt > lastRead.updatedAt
        val started = read.progression >= STARTED_FROM
        series.update(
            volume.copy(
                lastReadFileId = if (isLatest) fileId else volume.lastReadFileId,
                readingStatus =
                    if (started) {
                        volume.readingStatus.advancedTo(ReadingStatus.READING)
                    } else {
                        volume.readingStatus
                    }
            )
        )
    }
}
