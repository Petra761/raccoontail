package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import io.ktor.client.HttpClient
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/** Un catálogo en línea. Todos responden igual: agregar o quitar uno no toca lo demás. */
interface Catalog {
    val source: CatalogSource

    /** Si tiene obras de ese tipo. */
    fun covers(kind: SeriesKind): Boolean

    /**
     * Las obras de tipo [kind] que se parecen a [text], de más a menos parecida según el
     * catálogo.
     *
     * @throws CatalogException si no se pudo consultar.
     */
    suspend fun search(text: String, kind: SeriesKind): List<CatalogWork>

    /**
     * La misma obra con todos sus nombres y autores, si la búsqueda no los trae.
     *
     * @throws CatalogException si no se pudo consultar.
     */
    suspend fun complete(work: CatalogWork): CatalogWork = work
}

/** Por qué no se pudo consultar un catálogo. */
sealed class CatalogException(message: String, cause: Throwable? = null) :
    Exception(message, cause) {
    class NoConnection(cause: Throwable) : CatalogException("Sin conexión", cause)

    /** Pide esperar. [retryAfter] es `null` si no dice cuánto. */
    class Busy(val retryAfter: Duration?) : CatalogException("El catálogo pide esperar")

    class Failed(message: String, cause: Throwable? = null) : CatalogException(message, cause)
}

// Los límites de cada catálogo y de dónde salen están en docs/arquitectura.md, sección
// "Catálogos como piezas intercambiables". Aquí se deja un margen.
private val ANILIST_INTERVAL = 2_100.milliseconds
private val MANGAUPDATES_INTERVAL = 1.seconds
private val OPEN_LIBRARY_INTERVAL = 1_100.milliseconds

/**
 * Todos los catálogos, en el orden en que se consultan. Tiene que haber una sola lista en la
 * app: cada catálogo lleva la cuenta de cuándo se le preguntó por última vez.
 */
fun catalogs(client: HttpClient): List<Catalog> = listOf(
    AniListCatalog(client, RequestPacer(ANILIST_INTERVAL)),
    MangaUpdatesCatalog(client, RequestPacer(MANGAUPDATES_INTERVAL)),
    OpenLibraryCatalog(client, RequestPacer(OPEN_LIBRARY_INTERVAL))
)
