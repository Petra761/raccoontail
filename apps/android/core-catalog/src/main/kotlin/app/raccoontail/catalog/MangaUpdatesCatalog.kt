package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.titleKey
import io.ktor.client.HttpClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray

private const val URL = "https://api.mangaupdates.com/v1/series"

/** El final con el que distingue las novelas: "Overlord (Novel)". */
private val NOVEL_LABEL =
    Regex("""\s*[(（](?:light novel|novel|小説|小说)[)）]\s*$""", RegexOption.IGNORE_CASE)

/** Novelas ligeras y manga. Conoce más nombres que AniList y encuentra abreviaturas. */
internal class MangaUpdatesCatalog(
    private val client: HttpClient,
    private val pacer: RequestPacer
) : Catalog {
    override val source = CatalogSource.MANGAUPDATES

    override fun covers(kind: SeriesKind) = kind != SeriesKind.OTHER

    override suspend fun search(text: String, kind: SeriesKind): List<CatalogWork> {
        // Al pedir los tipos uno por uno quedan fuera los doujinshi.
        val types =
            if (kind == SeriesKind.LIGHT_NOVEL) {
                listOf("Novel")
            } else {
                listOf("Manga", "Manhwa", "Manhua")
            }
        val body =
            buildJsonObject {
                put("search", text)
                putJsonArray("type") { types.forEach { add(it) } }
                put("perpage", 10)
            }
        val response = pacer.run { client.fetchPosting<SearchResponse>("$URL/search", body) }
        return response.results.map { it.record.toWork(kind, otherTitles = listOfNotNull(it.hit)) }
    }

    override suspend fun complete(work: CatalogWork): CatalogWork {
        val series = pacer.run { client.fetch<Series>("$URL/${work.externalId}") }
        val otherTitles =
            work.titles.map { it.text } + series.associated.orEmpty().map { it.title }
        return series.toWork(work.kind, otherTitles)
    }

    private fun Series.toWork(kind: SeriesKind, otherTitles: List<String>): CatalogWork {
        val mainTitle = title.withoutLabel()
        return CatalogWork(
            source = source,
            externalId = "$id",
            kind = kind,
            titles =
                (
                    listOf(CatalogTitle(mainTitle, TitleType.ROMAJI)) +
                        otherTitles.map { CatalogTitle(it.withoutLabel(), TitleType.SYNONYM) }
                    ).distinctBy { titleKey(it.text) },
            authors = authors.orEmpty().filter { it.type == "Author" }.map { it.name },
            year = year?.toIntOrNull(),
            coverUrl = image?.url?.original,
            pageUrl = url
        )
    }

    private fun String.withoutLabel() = replace(NOVEL_LABEL, "")

    // Solo la forma de las respuestas que se usa.
    @Serializable
    private class SearchResponse(val results: List<Result>)

    /** @property hit el nombre que se parece a lo buscado, que puede no ser el principal. */
    @Serializable
    private class Result(val record: Series, @SerialName("hit_title") val hit: String? = null)

    @Serializable
    private class Series(
        @SerialName("series_id") val id: Long,
        val title: String,
        val url: String? = null,
        val year: String? = null,
        val image: Image? = null,
        val associated: List<OtherTitle>? = null,
        val authors: List<Author>? = null
    )

    @Serializable
    private class Image(val url: ImageUrl? = null)

    @Serializable
    private class ImageUrl(val original: String? = null)

    @Serializable
    private class OtherTitle(val title: String)

    @Serializable
    private class Author(val name: String, val type: String? = null)
}
