package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.LookupResult
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.matchWorks
import io.ktor.client.request.HttpRequestData
import io.ktor.http.content.TextContent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

/** Cada catálogo entiende sus propias respuestas. */
class CatalogsTest {
    @Test
    fun `AniList da la novela con todos sus nombres`() = runTest {
        val server = serverWith(savedResponse("anilist-search.json"))

        val works =
            server.catalog(CatalogSource.ANILIST).search("Too Many Losing Heroines!", NOVEL)

        val novel = works.first()
        assertEquals("135276", novel.externalId)
        assertEquals("Make Heroine ga Oosugiru!", novel.mainTitle)
        assertEquals("Too Many Losing Heroines!", novel.secondTitle)
        assertTrue(CatalogTitle("負けヒロインが多すぎる！", TitleType.NATIVE) in novel.titles)
        assertTrue(CatalogTitle("マケイン", TitleType.SYNONYM) in novel.titles)
        assertEquals(listOf("Takibi Amamori"), novel.authors)
        assertEquals(2021, novel.year)
        assertEquals("https://anilist.co/manga/135276", novel.pageUrl)
        assertEquals(
            LookupResult.Clear(novel),
            matchWorks("Too Many Losing Heroines!", NOVEL, works)
        )
        assertTrue(server.requests.single().text.contains("""["NOVEL"]"""))
    }

    @Test
    fun `MangaUpdates quita la etiqueta de novela del titulo`() = runTest {
        val server = serverWith(savedResponse("mangaupdates-search.json"))

        val works = server.catalog(CatalogSource.MANGAUPDATES).search("COTE 2nd Year", NOVEL)

        val novel = works.first()
        assertEquals("59261587001", novel.externalId)
        assertEquals(
            "Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e: 2-nensei-hen",
            novel.mainTitle
        )
        assertEquals("Classroom of the Elite: 2nd Year", novel.secondTitle)
        assertEquals(1, works[1].titles.size)
        assertEquals(2020, novel.year)
        assertTrue(server.requests.single().text.contains("""["Novel"]"""))
    }

    @Test
    fun `completar una obra trae sus otros nombres y su autor`() = runTest {
        val search = serverWith(savedResponse("mangaupdates-search.json"))
        val found = search.catalog(CatalogSource.MANGAUPDATES).search("COTE", NOVEL).first()
        val server = serverWith(savedResponse("mangaupdates-series.json"))

        val complete = server.catalog(CatalogSource.MANGAUPDATES).complete(found)

        assertEquals("/v1/series/59261587001", server.requests.single().url.encodedPath)
        assertEquals(
            listOf(
                "Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e: 2-nensei-hen",
                "Classroom of the Elite: 2nd Year",
                "Classroom of the Elite: Year 2",
                "ようこそ実力至上主義の教室へ　２年生編"
            ),
            complete.titles.map { it.text }
        )
        assertEquals(listOf("KINUGASA Shougo"), complete.authors)
    }

    @Test
    fun `Open Library da el libro con su portada`() = runTest {
        val server = serverWith(savedResponse("openlibrary-search.json"))

        val works = server.catalog(CatalogSource.OPEN_LIBRARY).search("la sombra", OTHER)

        val book = works.first()
        assertEquals("/works/OL278437W", book.externalId)
        assertEquals("La sombra del viento", book.mainTitle)
        assertEquals(listOf("Carlos Ruiz Zafón"), book.authors)
        assertEquals(2001, book.year)
        assertEquals("https://covers.openlibrary.org/b/id/10107644-L.jpg", book.coverUrl)
        assertNull(works[1].coverUrl)
        assertEquals("la sombra", server.requests.single().url.parameters["q"])
    }

    @Test
    fun `una obra a la que le faltan datos tambien sirve`() = runTest {
        val aniList =
            """{"data":{"Page":{"media":[{"id":1,"format":"NOVEL","title":{"romaji":null,
            "english":null,"native":"題"},"synonyms":[],"startDate":{"year":null},
            "coverImage":null,"staff":null},
            {"id":2,"format":"NOVEL","title":{"romaji":null,"english":null,"native":null}}]}}}"""
        val mangaUpdates =
            """{"results":[{"record":{"series_id":1,"title":"A","type":"Novel","year":"",
            "image":{"url":{"original":null,"thumb":null}}}}]}"""
        val openLibrary = """{"docs":[{"key":"/works/1","title":"A"}]}"""

        val works =
            listOf(
                CatalogSource.ANILIST to aniList,
                CatalogSource.MANGAUPDATES to mangaUpdates,
                CatalogSource.OPEN_LIBRARY to openLibrary
            ).map { (source, body) ->
                val kind = if (source == CatalogSource.OPEN_LIBRARY) OTHER else NOVEL
                serverWith(body).catalog(source).search("A", kind).single()
            }

        assertEquals(listOf("題", "A", "A"), works.map(CatalogWork::mainTitle))
        assertTrue(works.all { it.year == null && it.coverUrl == null && it.authors.isEmpty() })
    }

    @Test
    fun `cada catalogo busca los tipos que conoce`() {
        val catalogs = catalogs(serverWith("").client)

        fun sources(kind: SeriesKind) = catalogs.filter { it.covers(kind) }.map { it.source }
        val comics = listOf(CatalogSource.ANILIST, CatalogSource.MANGAUPDATES)
        assertEquals(comics, sources(NOVEL))
        assertEquals(comics, sources(SeriesKind.MANGA))
        assertEquals(listOf(CatalogSource.OPEN_LIBRARY), sources(OTHER))
    }

    @Test
    fun `un manga no pide doujinshi`() = runTest {
        val server = serverWith("""{"results":[]}""")

        server.catalog(CatalogSource.MANGAUPDATES).search("Overlord", SeriesKind.MANGA)

        val body = server.requests.single().text
        assertTrue(body.contains("""["Manga","Manhwa","Manhua"]"""))
        assertFalse(body.contains("Doujinshi"))
    }

    private val HttpRequestData.text get() = (body as TextContent).text

    private companion object {
        val NOVEL = SeriesKind.LIGHT_NOVEL
        val OTHER = SeriesKind.OTHER
    }
}
