package app.raccoontail.data.review

import androidx.room.withTransaction
import app.raccoontail.data.catalog.titleRows
import app.raccoontail.data.catalog.toSavedWork
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.ReviewItemEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.SeriesTitleEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.series.toShelfSeries
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesByTitle
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.advancedTo
import app.raccoontail.domain.titleKey
import javax.inject.Inject
import kotlin.time.Clock

/** Desde qué avance un libro cuenta como empezado: abrirlo para ver cuál es no basta. */
private const val STARTED_FROM = 0.02

/** Lo que cambió al aprobar, para poder deshacerlo. */
class Approval internal constructor(
    val fileIds: List<Long>,
    internal val newSeriesIds: List<Long> = emptyList(),
    internal val newVolumeIds: List<Long> = emptyList(),
    internal val newTitleIds: List<Long> = emptyList(),
    /** Cómo estaba el tomo al que se agregó el archivo. */
    internal val volumeBefore: VolumeEntity? = null,
    /** Qué se proponía para cada archivo. */
    internal val itemsBefore: List<ReviewItemEntity> = emptyList(),
    /** El archivo que recibió el progreso del que falta. */
    internal val movedProgress: MovedProgress? = null
)

/** @property before el que tenía [fileId], o `null` si no se había abierto. */
internal class MovedProgress(val fileId: Long, val before: ReadingProgressEntity?)

/** Pasa libros de la revisión al estante. */
class ApprovalRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val sameProgress: SameProgress,
    private val clock: Clock
) {
    private val files = database.bookFileDao()
    private val review = database.reviewDao()
    private val series = database.seriesDao()
    private val progress = database.readingProgressDao()
    private val catalog = database.catalogDao()

    /**
     * Aprueba esos libros. Cada uno entra en la serie que tenga su título o crea una. Si su
     * tomo ya está en el estante se queda en la revisión: ahí se elige entre agregarlo y
     * reemplazar el que hay.
     */
    suspend fun approve(fileIds: List<Long>): Approval = database.withTransaction {
        val pending = pendingBooks().associateBy { it.fileId }
        val itemsBefore = pending.keys.intersect(fileIds.toSet()).mapNotNull { review.byFile(it) }
        val approved = mutableListOf<Long>()
        val newSeriesIds = mutableListOf<Long>()
        val newVolumeIds = mutableListOf<Long>()
        val newTitleIds = mutableListOf<Long>()

        for (book in fileIds.mapNotNull(pending::get)) {
            val seriesId =
                SeriesByTitle(series.shelf().map { it.toShelfSeries() })
                    .find(book.title, book.kind, book.catalogEntryId, book.catalogSource)
                    ?.id
                    ?: createSeries(book).also { newSeriesIds += it }

            val volume = series.volume(seriesId, book.volumeNumber)
            if (volume != null && series.fileCount(volume.id) > 0) continue
            val volumeId =
                volume?.id ?: createVolume(seriesId, book).also { newVolumeIds += it }

            newTitleIds += addTitles(seriesId, book)
            place(book.fileId, volumeId)
            approved += book.fileId
        }
        Approval(
            approved,
            newSeriesIds,
            newVolumeIds,
            newTitleIds,
            itemsBefore = itemsBefore.filter { it.fileId in approved }
        )
    }

    /** Suma el archivo a un tomo que ya está en el estante. */
    suspend fun addToVolume(fileId: Long, volumeId: Long): Approval = database.withTransaction {
        val book = pendingBooks().find { it.fileId == fileId }
        val item = review.byFile(fileId)
        val volume = series.volume(volumeId)
        if (book == null || item == null || volume == null) {
            return@withTransaction Approval(emptyList())
        }

        val newTitleIds = addTitles(volume.seriesId, book)
        place(fileId, volumeId)
        Approval(
            listOf(fileId),
            newTitleIds = newTitleIds,
            volumeBefore = volume,
            itemsBefore = listOf(item)
        )
    }

    /** Devuelve a la revisión lo aprobado. Lo que entró después en esas series se queda. */
    suspend fun undo(approval: Approval) = database.withTransaction {
        for (item in approval.itemsBefore) {
            files.updateVolume(item.fileId, volumeId = null)
            // Mientras estuvo aprobado pudieron llegar opciones para su serie.
            if (item.status == ReviewStatus.PENDING_LOOKUP) catalog.deleteMatches(item.id)
            review.update(item.copy(updatedAt = clock.now()))
        }
        approval.volumeBefore?.let { before ->
            // Agregar un archivo no cambia la portada: si es otra, se eligió después.
            val now = series.volume(before.id) ?: before
            series.update(
                before.copy(
                    coverPath = now.coverPath,
                    coverSource = now.coverSource,
                    spineColor = now.spineColor
                )
            )
        }
        approval.movedProgress?.let { moved ->
            if (moved.before ==
                null
            ) {
                progress.delete(listOf(moved.fileId))
            } else {
                progress.save(moved.before)
            }
        }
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
                pendingBooks().find { it.fileId == fileId } ?: return@withTransaction false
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

    /**
     * Pone el archivo [fileId] en un tomo cuyo archivo no se encuentra. La lectura sigue en el
     * mismo porcentaje, y el que falta se queda en el tomo con sus marcadores, por si vuelve.
     * Devuelve `null`, sin cambiar nada, si el archivo nuevo no se puede abrir.
     */
    suspend fun useForMissing(fileId: Long, volumeId: Long): Approval? {
        val current = progress.latestOfVolume(volumeId)
        val moved = current?.let { (progressIn(fileId, it) ?: return null) }

        return database.withTransaction {
            val progressBefore = progress.byFile(fileId)
            val approval = addToVolume(fileId, volumeId)
            // Ya no estaba en la revisión.
            if (approval.fileIds.isEmpty() || moved == null) return@withTransaction approval
            // Si el nuevo ya se había leído después, se queda por donde iba.
            if (progressBefore != null && progressBefore.updatedAt > moved.updatedAt) {
                return@withTransaction approval
            }
            progress.save(moved)
            series.updateLastReadFile(volumeId, fileId)
            Approval(
                fileIds = approval.fileIds,
                newTitleIds = approval.newTitleIds,
                volumeBefore = approval.volumeBefore,
                itemsBefore = approval.itemsBefore,
                movedProgress = MovedProgress(fileId, progressBefore)
            )
        }
    }

    private suspend fun progressIn(fileId: Long, current: ReadingProgressEntity) =
        files.byId(fileId)?.let { sameProgress.inFile(it, current) }

    private suspend fun pendingBooks() = review.pending().map { it.toPendingBook() }

    private suspend fun createSeries(book: PendingBook): Long {
        val work = book.catalogEntryId?.let { catalog.byId(it) }?.toSavedWork()?.work
        val id =
            series.insert(
                SeriesEntity(
                    kind = book.kind,
                    primaryTitle = book.title,
                    catalogEntryId = book.catalogEntryId,
                    createdAt = clock.now()
                )
            )
        // El catálogo los trae todos; el archivo, solo el primero. Si no coinciden, manda el
        // del archivo o el que escribió el usuario.
        val fromBook = book.author
        val fromCatalog = work?.authors.orEmpty()
        val authors =
            if (fromBook == null || fromBook in fromCatalog) {
                fromCatalog
            } else {
                listOf(fromBook)
            }
        for (author in authors) {
            series.insertAuthor(author)
            series.linkAuthor(id, author)
        }
        if (work != null) series.insertTitles(work.titleRows(id, book.title))
        return id
    }

    private suspend fun createVolume(seriesId: Long, book: PendingBook): Long = series.insert(
        VolumeEntity(
            seriesId = seriesId,
            number = book.volumeNumber,
            coverPath = book.coverPath,
            coverSource = book.coverPath?.let { coverSource(it, book.catalogEntryId) },
            createdAt = clock.now()
        )
    )

    private suspend fun coverSource(coverPath: String, entryId: Long?): CoverSource {
        val fromCatalog = entryId?.let { catalog.byId(it) }?.coverPath
        return if (coverPath == fromCatalog) CoverSource.CATALOG else CoverSource.FILE
    }

    /**
     * Guarda los títulos del libro que la serie aún no tiene. Gracias a ellos, el próximo
     * tomo la encuentra aunque venga con otro nombre. Devuelve los que añadió.
     */
    private suspend fun addTitles(seriesId: Long, book: PendingBook): List<Long> {
        val file = files.byId(book.fileId) ?: return emptyList()
        val known = series.shelf().first { it.series.id == seriesId }
        val knownKeys =
            (known.otherTitles.map { it.title } + known.series.primaryTitle).map(::titleKey)

        // El título que traía el archivo, por si el usuario lo corrigió.
        val new =
            (listOf(FileTitle(book.title, TitleType.OTHER)) + file.fileTitles())
                .distinctBy { titleKey(it.title) }
                .filter { titleKey(it.title) !in knownKeys }
        return series.insertTitles(
            new.map {
                SeriesTitleEntity(seriesId = seriesId, title = it.title, titleType = it.type)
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
        val status =
            if (read.progression >= STARTED_FROM) {
                volume.readingStatus.advancedTo(ReadingStatus.READING)
            } else {
                volume.readingStatus
            }
        series.update(
            volume.copy(
                lastReadFileId = if (isLatest) fileId else volume.lastReadFileId,
                readingStatus = status,
                statusChangedAt =
                    if (status == volume.readingStatus) volume.statusChangedAt else clock.now()
            )
        )
    }
}
