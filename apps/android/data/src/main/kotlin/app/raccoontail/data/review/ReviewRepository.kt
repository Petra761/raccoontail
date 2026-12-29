package app.raccoontail.data.review

import androidx.room.withTransaction
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.ProposalSource
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReviewItemEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.series.toShelfSeries
import app.raccoontail.domain.BookClues
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.recognizeBook
import app.raccoontail.domain.reviewList
import app.raccoontail.domain.titleKey
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Un archivo que no vuelve a la revisión salvo que el usuario lo recupere. */
data class IgnoredFile(val fileId: Long, val fileName: String, val reason: IgnoreReason)

/** Lo que el usuario escribe en "Completar datos" y vale para uno o varios archivos. */
data class BookCorrection(val title: String, val kind: SeriesKind, val author: String?)

/** La lista de revisión y lo que se puede hacer con ella antes de aprobar. */
class ReviewRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val clock: Clock
) {
    private val files = database.bookFileDao()
    private val review = database.reviewDao()

    /** Todos los libros por revisar, sin agrupar. */
    val pending: Flow<List<PendingBook>> =
        review
            .observePending()
            .map { rows -> rows.map { it.toPendingBook() } }
            .distinctUntilChanged()

    /** Las tarjetas de la lista. Se ordenan otra vez al cambiar un libro o el estante. */
    val entries: Flow<List<ReviewEntry>> =
        combine(
            pending,
            database.seriesDao().observeShelf(),
            review.observeSuggestions()
        ) { books, shelf, suggestions ->
            reviewList(
                books,
                shelf.map { it.toShelfSeries() },
                suggestions.map { it.toSuggestion() }
            )
        }.distinctUntilChanged()

    /** Cuántas series del estante tienen una sugerencia sin responder. */
    val suggestionCount: Flow<Int> =
        review.observeSuggestions().map { it.size }.distinctUntilChanged()

    val ignored: Flow<List<IgnoredFile>> = review.observeIgnored().distinctUntilChanged()

    /** Cambia los datos de un archivo. Lo que escribe el usuario ya no hay que comprobarlo. */
    suspend fun correct(fileId: Long, correction: BookCorrection, volumeNumber: Double?) =
        database.withTransaction {
            val item = review.byFile(fileId) ?: return@withTransaction
            save(item, correction, volumeNumber, needsCheck = false)
        }

    /** Cambia los datos de todo un grupo. Cada archivo conserva su tomo. */
    suspend fun correctAll(fileIds: List<Long>, correction: BookCorrection) =
        database.withTransaction {
            for (fileId in fileIds) {
                val item = review.byFile(fileId) ?: continue
                val file = files.byId(fileId) ?: continue
                save(
                    item,
                    correction,
                    volumeNumber = item.proposedVolumeNumber,
                    // El título ya es seguro. El tomo, solo si lo era.
                    needsCheck = item.needsCheck && !recognizeBook(file.clues()).isVolumeSure
                )
            }
        }

    private suspend fun save(
        item: ReviewItemEntity,
        correction: BookCorrection,
        volumeNumber: Double?,
        needsCheck: Boolean
    ) {
        val corrected =
            item.copy(
                proposedTitle = correction.title,
                proposedKind = correction.kind,
                proposedAuthor = correction.author,
                proposedVolumeNumber = volumeNumber,
                needsCheck = needsCheck,
                updatedAt = clock.now()
            )
        val isSameWork =
            item.proposedKind == correction.kind &&
                titleKey(item.proposedTitle.orEmpty()) == titleKey(correction.title)
        val isFoundOrWaiting =
            item.chosenCatalogEntryId != null || item.status == ReviewStatus.PENDING_LOOKUP
        if (isSameWork && isFoundOrWaiting) {
            review.update(corrected)
        } else {
            // Manda lo que escribió el usuario. Si había opciones, es que ninguna le sirvió.
            database.catalogDao().deleteMatches(item.id)
            review.update(
                corrected.copy(
                    status = ReviewStatus.READY,
                    proposalSource = ProposalSource.FILE_ONLY,
                    chosenCatalogEntryId = null
                )
            )
        }
    }

    /** Deja de proponer un archivo que es una copia o que no se puede abrir. */
    suspend fun ignore(fileId: Long) = database.withTransaction {
        val isUnreadable = review.byFile(fileId)?.unreadableReason != null
        val reason = if (isUnreadable) IgnoreReason.UNREADABLE else IgnoreReason.DUPLICATE
        files.updateIgnored(fileId, reason, clock.now())
        review.updateStatus(fileId, ReviewStatus.IGNORED, clock.now())
    }

    /** Devuelve a la revisión un archivo ignorado. */
    suspend fun restore(fileId: Long) = database.withTransaction {
        files.updateIgnored(fileId, reason = null, at = null)
        // Sin ficha de revisión se importa otra vez, como uno nuevo.
        val item = review.byFile(fileId) ?: return@withTransaction
        val status =
            when {
                item.unreadableReason != null -> ReviewStatus.UNREADABLE

                item.lastLookupAt == null && item.chosenCatalogEntryId == null ->
                    ReviewStatus.PENDING_LOOKUP

                else -> ReviewStatus.READY
            }
        review.updateStatus(fileId, status, clock.now())
    }
}

/** Las pistas que quedaron guardadas al importar el archivo. */
internal fun BookFileEntity.clues() = BookClues(
    fileName = fileName,
    title = embeddedTitle,
    series = embeddedSeries,
    volumeNumber = embeddedVolumeNumber
)
