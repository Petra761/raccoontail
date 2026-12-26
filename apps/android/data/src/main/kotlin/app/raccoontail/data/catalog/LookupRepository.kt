package app.raccoontail.data.catalog

import androidx.room.withTransaction
import app.raccoontail.data.database.ProposalSource
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReviewItemEntity
import app.raccoontail.data.database.ReviewMatchEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.review.joining
import app.raccoontail.data.review.toPendingBook
import app.raccoontail.data.series.toShelfSeries
import app.raccoontail.domain.LookupResult
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesByTitle
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.titleKey
import javax.inject.Inject
import kotlin.time.Clock

/** Cuántas veces puede fallar el catálogo con un libro antes de dejar de intentarlo. */
private const val MAX_FAILURES = 5

/** Una obra que falta buscar en los catálogos. */
sealed interface Lookup {
    val title: String
    val kind: SeriesKind

    /** Archivos en revisión de una misma serie. */
    data class Files(
        val fileIds: List<Long>,
        override val title: String,
        override val kind: SeriesKind
    ) : Lookup

    /** Una serie que se aprobó sin consultar. */
    data class Series(
        val seriesId: Long,
        override val title: String,
        override val kind: SeriesKind
    ) : Lookup
}

/** La cola de consultas a los catálogos y lo que cambia con cada respuesta. */
class LookupRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val catalog: CatalogRepository,
    private val clock: Clock
) {
    private val review = database.reviewDao()
    private val series = database.seriesDao()
    private val matches = database.catalogDao()

    /** Lo que falta consultar, con los tomos de cada serie juntos. */
    suspend fun waiting(): List<Lookup> = database.withTransaction {
        joinKnownSeries()
        val files =
            booksWaiting()
                .groupBy { it.kind to titleKey(it.title) }
                .map { (_, books) ->
                    Lookup.Files(books.map { it.fileId }, books.first().title, books.first().kind)
                }
        files + review.seriesToLookUp().map { Lookup.Series(it.id, it.primaryTitle, it.kind) }
    }

    /**
     * Guarda lo que contestaron los catálogos. Devuelve la obra encontrada si hace falta su
     * portada, porque algún archivo no trae la suya.
     */
    suspend fun saveResult(lookup: Lookup, result: LookupResult): SavedWork? =
        database.withTransaction {
            when (lookup) {
                is Lookup.Files -> saveForFiles(lookup, result)
                is Lookup.Series -> saveForSeries(lookup, result)
            }
        }

    /** El catálogo falló. No cuenta si faltaba internet: eso no es un fallo. */
    suspend fun saveFailure(lookup: Lookup) = database.withTransaction {
        val items =
            when (lookup) {
                is Lookup.Files -> itemsStillWaiting(lookup)
                is Lookup.Series -> review.itemsOfSeries(lookup.seriesId)
            }
        for (item in items) {
            val attempts = item.lookupAttempts + 1
            val isLast = attempts >= MAX_FAILURES
            review.update(
                item.copy(
                    lookupAttempts = attempts,
                    lastLookupAt = if (isLast) clock.now() else null,
                    status =
                        if (isLast && lookup is Lookup.Files) {
                            ReviewStatus.LOOKUP_FAILED
                        } else {
                            item.status
                        },
                    updatedAt = clock.now()
                )
            )
        }
    }

    private suspend fun saveForFiles(lookup: Lookup.Files, result: LookupResult): SavedWork? {
        // Mientras se consultaba, el usuario pudo aprobar otro tomo de la misma serie.
        joinKnownSeries()
        val items = itemsStillWaiting(lookup)
        if (items.isEmpty()) return null
        return when (result) {
            is LookupResult.Clear -> {
                val saved = catalog.save(listOf(result.work)).single()
                for (item in items) {
                    finish(
                        item.copy(
                            status = ReviewStatus.READY,
                            proposalSource = ProposalSource.CATALOG,
                            proposedTitle = saved.work.mainTitle,
                            chosenCatalogEntryId = saved.id
                        )
                    )
                }
                saved.takeIf { items.any { it.proposedCoverPath == null } }
            }

            is LookupResult.Options -> {
                saveOptions(items, result)
                items.forEach { finish(it.copy(status = ReviewStatus.READY)) }
                null
            }

            LookupResult.NoMatch -> {
                items.forEach { finish(it.copy(status = ReviewStatus.NO_MATCH)) }
                null
            }
        }
    }

    /** Una serie del estante no cambia: solo recibe una sugerencia. */
    private suspend fun saveForSeries(lookup: Lookup.Series, result: LookupResult): SavedWork? {
        // Pudo identificarla el usuario mientras se consultaba.
        if (review.seriesToLookUp().none { it.id == lookup.seriesId }) return null
        val items = review.itemsOfSeries(lookup.seriesId)
        return when (result) {
            is LookupResult.Clear -> {
                val saved = catalog.save(listOf(result.work)).single()
                items.forEach {
                    finish(
                        it.copy(
                            status = ReviewStatus.SUGGESTION,
                            chosenCatalogEntryId = saved.id
                        )
                    )
                }
                saved.takeIf { series.hasVolumeWithoutCover(lookup.seriesId) }
            }

            is LookupResult.Options -> {
                saveOptions(items, result)
                items.forEach { finish(it.copy(status = ReviewStatus.SUGGESTION)) }
                null
            }

            LookupResult.NoMatch -> {
                items.forEach { finish(it) }
                null
            }
        }
    }

    private suspend fun saveOptions(items: List<ReviewItemEntity>, options: LookupResult.Options) {
        val saved = catalog.save(options.works.map { it.work })
        for (item in items) {
            matches.deleteMatches(item.id)
            matches.insertMatches(
                saved.zip(options.works) { work, option ->
                    ReviewMatchEntity(
                        reviewItemId = item.id,
                        catalogEntryId = work.id,
                        score = option.score
                    )
                }
            )
        }
    }

    private suspend fun finish(item: ReviewItemEntity) =
        review.update(item.copy(lastLookupAt = clock.now(), updatedAt = clock.now()))

    /**
     * Un tomo de una serie que ya está en el estante no se consulta: entra en ella. Si le
     * falta el catálogo, la sugerencia es para la serie entera.
     */
    private suspend fun joinKnownSeries() {
        val byTitle = SeriesByTitle(series.shelf().map { it.toShelfSeries() })
        for (book in booksWaiting()) {
            val known = byTitle.find(book.title, book.kind) ?: continue
            val item = review.byFile(book.fileId) ?: continue
            review.update(item.joining(known))
        }
    }

    private suspend fun booksWaiting(): List<PendingBook> = review
        .pending()
        .map { it.toPendingBook() }
        .filter { it.lookup == LookupState.WAITING && it.copyOf == null }

    /** Los que no cambió el usuario mientras se consultaba. */
    private suspend fun itemsStillWaiting(lookup: Lookup.Files): List<ReviewItemEntity> {
        val waiting =
            booksWaiting()
                .filter { it.kind == lookup.kind && titleKey(it.title) == titleKey(lookup.title) }
                .map { it.fileId }
        return lookup.fileIds.filter { it in waiting }.mapNotNull { review.byFile(it) }
    }
}
