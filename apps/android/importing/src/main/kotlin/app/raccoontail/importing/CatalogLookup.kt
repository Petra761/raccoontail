package app.raccoontail.importing

import app.raccoontail.catalog.Catalog
import app.raccoontail.catalog.CatalogException
import app.raccoontail.data.catalog.Lookup
import app.raccoontail.data.catalog.LookupRepository
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.LookupResult
import app.raccoontail.domain.matchWorks
import app.raccoontail.domain.withoutRepeated
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

/** Si un catálogo pide esperar más que esto, se deja para otra vez. */
private val LONGEST_WAIT = 60.seconds

/** Pregunta a los catálogos por cada libro de la cola, de uno en uno. */
class CatalogLookup @Inject constructor(
    private val lookups: LookupRepository,
    private val catalogs: @JvmSuppressWildcards List<Catalog>,
    private val covers: CoverDownloads
) {
    /** Devuelve `false` si queda algo por intentar otra vez. */
    suspend fun run(): Boolean {
        val tried = mutableSetOf<Lookup>()
        val resting = mutableSetOf<Catalog>()
        var isComplete = true
        while (true) {
            // Se mira la cola cada vez: mientras tanto pueden llegar libros o irse otros.
            val lookup = lookups.waiting().find { it !in tried } ?: return isComplete
            tried += lookup
            when (val answer = ask(lookup, resting)) {
                is Answer.Found ->
                    lookups.saveResult(lookup, answer.result)?.let { covers.withCover(it) }

                Answer.Failed -> {
                    lookups.saveFailure(lookup)
                    isComplete = false
                }

                // No es culpa del libro: no cuenta como intento.
                Answer.Busy -> isComplete = false
            }
        }
    }

    private sealed interface Answer {
        class Found(val result: LookupResult) : Answer

        data object Failed : Answer

        data object Busy : Answer
    }

    /**
     * Pregunta a los catálogos en orden y para en la primera coincidencia clara. Si no la hay,
     * junta lo que se parece de todos.
     *
     * @param resting los que pidieron esperar mucho y aquellos a los que no se llega, por no
     *   haber internet o por estar caídos. No se les pregunta más en esta tanda.
     */
    private suspend fun ask(lookup: Lookup, resting: MutableSet<Catalog>): Answer {
        val found = mutableListOf<CatalogWork>()
        var problem: Answer? = null
        for (catalog in catalogs.filter { it.covers(lookup.kind) }) {
            if (catalog in resting) {
                problem = problem ?: Answer.Busy
                continue
            }
            try {
                val works = searchWaiting(catalog, lookup)
                val match = matchWorks(lookup.title, lookup.kind, works)
                if (match is LookupResult.Clear) {
                    return Answer.Found(LookupResult.Clear(catalog.completeIfPossible(match.work)))
                }
                found += works
            } catch (_: CatalogException.Failed) {
                problem = Answer.Failed
            } catch (_: CatalogException) {
                resting += catalog
                problem = problem ?: Answer.Busy
            }
        }
        val match = matchWorks(lookup.title, lookup.kind, found.withoutRepeated())
        // Que un catálogo no la tenga no dice nada si el otro no contestó.
        return problem.takeIf { match == LookupResult.NoMatch } ?: Answer.Found(match)
    }

    /** Si el catálogo pide esperar un poco, espera y repite una vez. */
    private suspend fun searchWaiting(catalog: Catalog, lookup: Lookup): List<CatalogWork> = try {
        catalog.search(lookup.title, lookup.kind)
    } catch (busy: CatalogException.Busy) {
        val wait = busy.retryAfter ?: LONGEST_WAIT
        if (wait > LONGEST_WAIT) throw busy
        delay(wait)
        catalog.search(lookup.title, lookup.kind)
    }
}

/** La obra con todos sus nombres o, si el catálogo falla, con los que ya se saben. */
internal suspend fun Catalog.completeIfPossible(work: CatalogWork): CatalogWork = try {
    complete(work)
} catch (_: CatalogException) {
    work
}
