package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import io.ktor.client.HttpClient
import io.ktor.client.request.parameter
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable

private const val SITE = "https://openlibrary.org"
private const val COVERS = "https://covers.openlibrary.org/b/id"

/** Los libros que no son novela ligera ni manga. */
internal class OpenLibraryCatalog(private val client: HttpClient, private val pacer: RequestPacer) :
    Catalog {
    override val source = CatalogSource.OPEN_LIBRARY

    override fun covers(kind: SeriesKind) = kind == SeriesKind.OTHER

    override suspend fun search(text: String, kind: SeriesKind): List<CatalogWork> {
        val response =
            pacer.run {
                client.fetch<Response>("$SITE/search.json") {
                    parameter("q", text)
                    parameter("limit", 10)
                    parameter("fields", "key,title,author_name,first_publish_year,cover_i")
                }
            }
        return response.docs.map { book ->
            CatalogWork(
                source = source,
                externalId = book.key,
                kind = SeriesKind.OTHER,
                titles = listOf(CatalogTitle(book.title, TitleType.OTHER)),
                authors = book.authors,
                year = book.year,
                coverUrl = book.coverId?.let { "$COVERS/$it-L.jpg" },
                pageUrl = SITE + book.key
            )
        }
    }

    // Solo la forma de la respuesta que se usa.
    @Serializable
    private class Response(val docs: List<Book>)

    @Serializable
    private class Book(
        val key: String,
        val title: String,
        @SerialName("author_name") val authors: List<String> = emptyList(),
        @SerialName("first_publish_year") val year: Int? = null,
        @SerialName("cover_i") val coverId: Long? = null
    )
}
