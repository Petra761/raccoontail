package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import io.ktor.client.HttpClient
import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.add
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import kotlinx.serialization.json.putJsonArray
import kotlinx.serialization.json.putJsonObject

private const val URL = "https://graphql.anilist.co"

/** Para AniList, las novelas y los cómics son del tipo MANGA; los distingue el formato. */
private val QUERY =
    """
    query (${'$'}search: String, ${'$'}formats: [MediaFormat]) {
      Page(perPage: 10) {
        media(search: ${'$'}search, type: MANGA, format_in: ${'$'}formats) {
          id
          siteUrl
          format
          title { romaji english native }
          synonyms
          startDate { year }
          coverImage { large }
          staff(perPage: 10) { edges { role node { name { full } } } }
        }
      }
    }
    """.trimIndent()

/** Novelas ligeras y manga. Es el que mejor separa el título romanizado del inglés. */
internal class AniListCatalog(private val client: HttpClient, private val pacer: RequestPacer) :
    Catalog {
    override val source = CatalogSource.ANILIST

    override fun covers(kind: SeriesKind) = kind != SeriesKind.OTHER

    override suspend fun search(text: String, kind: SeriesKind): List<CatalogWork> {
        val formats =
            if (kind == SeriesKind.LIGHT_NOVEL) listOf("NOVEL") else listOf("MANGA", "ONE_SHOT")
        val body =
            buildJsonObject {
                put("query", QUERY)
                putJsonObject("variables") {
                    put("search", text)
                    putJsonArray("formats") { formats.forEach { add(it) } }
                }
            }
        val response = pacer.run { client.fetchPosting<Response>(URL, body) }
        return response.data.page.media.mapNotNull { it.toWork(kind) }
    }

    private fun Media.toWork(kind: SeriesKind): CatalogWork? {
        val titles =
            listOfNotNull(
                title.romaji?.let { CatalogTitle(it, TitleType.ROMAJI) },
                title.english?.let { CatalogTitle(it, TitleType.ENGLISH) },
                title.native?.let { CatalogTitle(it, TitleType.NATIVE) }
            ) + synonyms.map { CatalogTitle(it, TitleType.SYNONYM) }
        if (titles.isEmpty()) return null
        return CatalogWork(
            source = source,
            externalId = "$id",
            kind = kind,
            titles = titles,
            // "Story", "Story & Art" u "Original Story".
            authors =
                staff
                    ?.edges
                    .orEmpty()
                    .filter { "Story" in it.role.orEmpty() }
                    .mapNotNull { it.node?.name?.full }
                    .distinct(),
            year = startDate?.year,
            coverUrl = coverImage?.large,
            pageUrl = siteUrl
        )
    }

    // Solo la forma de la respuesta que se usa.
    @Serializable
    private class Response(val data: Data)

    @Serializable
    private class Data(@SerialName("Page") val page: Page)

    @Serializable
    private class Page(val media: List<Media>)

    @Serializable
    private class Media(
        val id: Long,
        val title: Titles,
        val siteUrl: String? = null,
        val synonyms: List<String> = emptyList(),
        val startDate: Date? = null,
        val coverImage: Cover? = null,
        val staff: Staff? = null
    )

    @Serializable
    private class Titles(
        val romaji: String? = null,
        val english: String? = null,
        val native: String? = null
    )

    @Serializable
    private class Date(val year: Int? = null)

    @Serializable
    private class Cover(val large: String? = null)

    @Serializable
    private class Staff(val edges: List<StaffEdge> = emptyList())

    @Serializable
    private class StaffEdge(val role: String? = null, val node: Person? = null)

    @Serializable
    private class Person(val name: PersonName? = null)

    @Serializable
    private class PersonName(val full: String? = null)
}
