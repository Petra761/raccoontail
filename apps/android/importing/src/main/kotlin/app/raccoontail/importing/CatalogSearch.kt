package app.raccoontail.importing

import app.raccoontail.catalog.Catalog
import app.raccoontail.catalog.CatalogException
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.titleSimilarity
import app.raccoontail.domain.withoutRepeated
import javax.inject.Inject
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.coroutineScope

/** Por qué pueden faltar obras en una búsqueda. */
enum class SearchProblem {
    OFFLINE,
    SOME_FAILED,
    ALL_FAILED
}

data class SearchOutcome(val works: List<SavedWork>, val problem: SearchProblem? = null)

/** La búsqueda a mano en los catálogos. */
class CatalogSearch @Inject constructor(
    private val saved: CatalogRepository,
    private val catalogs: @JvmSuppressWildcards List<Catalog>,
    private val covers: CoverDownloads
) {
    /**
     * Todo lo que encuentran los catálogos, lo más parecido primero. Si alguno falla, añade lo
     * que ya se había consultado.
     */
    suspend fun search(text: String, kind: SeriesKind): SearchOutcome {
        val answers =
            coroutineScope {
                catalogs
                    .filter { it.covers(kind) }
                    .map { async { it.answerTo(text, kind) } }
                    .awaitAll()
            }
        val failures = answers.mapNotNull { it.failure }
        val problem =
            when {
                failures.isEmpty() -> null
                failures.size < answers.size -> SearchProblem.SOME_FAILED
                failures.all { it is CatalogException.NoConnection } -> SearchProblem.OFFLINE
                else -> SearchProblem.ALL_FAILED
            }

        val found = saved.save(answers.flatMap { it.works }.withoutRepeated())
        val known = if (problem == null) emptyList() else saved.searchSaved(text, kind)
        return SearchOutcome(
            works = (found + known).distinctBy {
                it.id
            }.sortedByDescending { it.similarityTo(text) },
            problem = problem
        )
    }

    /** La obra elegida, con todos sus nombres y su portada si se pueden traer. */
    suspend fun choose(entryId: Long): SavedWork? {
        val chosen = saved.byId(entryId) ?: return null
        val work =
            catalogs
                .find { it.source == chosen.work.source }
                ?.completeIfPossible(chosen.work)
                ?: chosen.work
        return covers.withCover(saved.save(listOf(work)).single())
    }

    private class Answer(val works: List<CatalogWork>, val failure: CatalogException?)

    private suspend fun Catalog.answerTo(text: String, kind: SeriesKind) = try {
        Answer(search(text, kind), failure = null)
    } catch (e: CatalogException) {
        Answer(emptyList(), e)
    }

    private fun SavedWork.similarityTo(text: String) =
        work.titles.maxOf { titleSimilarity(text, it.text) }
}
