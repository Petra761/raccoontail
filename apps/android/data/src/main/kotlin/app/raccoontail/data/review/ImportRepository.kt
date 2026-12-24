package app.raccoontail.data.review

import androidx.room.withTransaction
import app.raccoontail.data.book.BookDetails
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.ProposalSource
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReviewItemEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.series.toShelfSeries
import app.raccoontail.domain.BookClues
import app.raccoontail.domain.SeriesByTitle
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.domain.recognizeBook
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.flow.first

/** Un libro nuevo que hay que abrir para saber qué es. */
data class FileToImport(
    val id: Long,
    val uri: String,
    val fileName: String,
    val relativePath: String,
    val watchedFolderName: String,
    val fingerprint: String?
) {
    /** La carpeta donde está: la que eligió el usuario o una de sus subcarpetas. */
    val folderName: String
        get() =
            relativePath
                .substringBeforeLast('/', missingDelimiterValue = watchedFolderName)
                .substringAfterLast('/')
}

/** Guarda en la lista de revisión lo que la app propone para cada libro nuevo. */
class ImportRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val covers: CoverFiles,
    private val clock: Clock
) {
    private val files = database.bookFileDao()
    private val review = database.reviewDao()

    suspend fun filesToImport(): List<FileToImport> = review.observeFilesToImport().first()

    /**
     * Propone obra y tomo para [file] a partir de lo que trae por dentro. Queda en la cola de
     * los catálogos, salvo que sea de una serie que ya está en el estante.
     */
    suspend fun saveProposal(file: FileToImport, details: BookDetails) {
        val coverPath = details.cover?.let { covers.save(it, file.fingerprint ?: "${file.id}") }
        val book =
            recognizeBook(
                BookClues(
                    fileName = file.fileName,
                    folderName = file.folderName,
                    title = details.title,
                    series = details.series,
                    volumeNumber = details.volumeNumber,
                    subjects = details.subjects
                )
            )
        save(
            fileId = file.id,
            withDetails = {
                it.copy(
                    language = details.language,
                    embeddedTitle = details.title,
                    embeddedAuthor = details.author,
                    embeddedSeries = details.series,
                    embeddedVolumeNumber = details.volumeNumber
                )
            },
            item =
                newItem(file.id, ReviewStatus.PENDING_LOOKUP).copy(
                    proposedTitle = book.title,
                    proposedVolumeNumber = book.volumeNumber,
                    proposedKind = book.kind,
                    proposedAuthor = details.author,
                    proposedCoverPath = coverPath,
                    needsCheck = book.needsCheck
                )
        )
    }

    suspend fun saveUnreadable(file: FileToImport, reason: UnreadableReason) = save(
        fileId = file.id,
        withDetails = { it },
        item =
            newItem(file.id, ReviewStatus.UNREADABLE).copy(
                proposedTitle = file.fileName,
                unreadableReason = reason
            )
    )

    private suspend fun save(
        fileId: Long,
        withDetails: (BookFileEntity) -> BookFileEntity,
        item: ReviewItemEntity
    ) = database.withTransaction {
        // Mientras se leía pudo unirse a otro registro del mismo libro.
        val row = files.byId(fileId) ?: return@withTransaction
        files.update(withDetails(row))
        review.delete(fileId)
        val known =
            item.proposedKind?.let { kind ->
                SeriesByTitle(database.seriesDao().shelf().map { it.toShelfSeries() })
                    .find(item.proposedTitle.orEmpty(), kind)
            }
        review.insert(
            (if (known == null) item else item.joining(known))
                .copy(duplicateOfFileId = review.originalOf(fileId))
        )
    }

    private fun newItem(fileId: Long, status: ReviewStatus): ReviewItemEntity {
        val now = clock.now()
        return ReviewItemEntity(
            fileId = fileId,
            status = status,
            proposalSource = ProposalSource.FILE_ONLY,
            createdAt = now,
            updatedAt = now
        )
    }
}
