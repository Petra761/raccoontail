package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CatalogMatchingTest {
    private val makeine =
        work("Make Heroine ga Oosugiru!", "Too Many Losing Heroines!")
    private val shortStories =
        work("Make Heroine ga Oosugiru!: SSS", "Too Many Losing Heroines! Short Stories")

    @Test
    fun `un titulo igual en una sola obra es una coincidencia clara`() {
        val result = match("too many losing heroines", makeine, shortStories)

        assertEquals(LookupResult.Clear(makeine), result)
    }

    @Test
    fun `el mismo titulo en dos obras pide elegir`() {
        val one = work("La sombra del viento", kind = SeriesKind.OTHER, id = "1")
        val other = one.copy(externalId = "2")

        val result = matchWorks("La sombra del viento", SeriesKind.OTHER, listOf(one, other))

        assertEquals(listOf(one, other), result.options)
    }

    @Test
    fun `solo cuentan las obras del mismo tipo`() {
        val manga =
            work(
                "Make Heroine ga Oosugiru! @comic",
                "Too Many Losing Heroines!",
                kind = SeriesKind.MANGA
            )

        assertEquals(
            LookupResult.Clear(makeine),
            match("Too Many Losing Heroines!", manga, makeine)
        )
    }

    @Test
    fun `una abreviatura ofrece la obra parecida`() {
        val secondYear =
            work(
                "Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e: 2-nensei-hen",
                "Classroom of the Elite: 2nd Year"
            )
        val thirdYear =
            work(
                "Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e: 3-nensei-hen",
                "Classroom of the Elite: 3rd Year"
            )

        val result = match("COTE 2nd Year", thirdYear, work("One Year Marriage"), secondYear)

        assertEquals(listOf(secondYear), result.options)
    }

    @Test
    fun `una palabra que esta en el titulo basta para ofrecerlo`() {
        assertEquals(0.6, titleSimilarity("makeine", "Makeine: Too Many Losing Heroines!"), 0.001)
        assertEquals(1.0, titleSimilarity("Overlord!", "overlord"), 0.001)
    }

    @Test
    fun `sin nada parecido no hay coincidencia`() {
        val result = match(
            "Youzitsu",
            work("Kouritsu Kuriya Madoushi"),
            work("Teisou Gyakuten Sekai de Yuiitsu no Otoko Kishi no Ore")
        )

        assertEquals(LookupResult.NoMatch, result)
    }

    @Test
    fun `un titulo de una letra o de signos no falla`() {
        assertEquals(LookupResult.NoMatch, match("!", makeine))
        assertEquals(LookupResult.NoMatch, match("K", makeine))
    }

    @Test
    fun `hay cinco opciones como maximo`() {
        val works = (1..8).map { work("Overlord" + " de Sangre".repeat(it), id = "$it") }

        val options = (matchWorks("Overlord", LIGHT_NOVEL, works) as LookupResult.Options).works

        assertEquals(5, options.size)
        assertTrue(options.zipWithNext().all { (one, next) -> one.score >= next.score })
    }

    @Test
    fun `la misma obra en dos catalogos aparece una vez`() {
        val inOther = makeine.copy(source = CatalogSource.MANGAUPDATES, externalId = "9")
        val manga = inOther.copy(kind = SeriesKind.MANGA)

        assertEquals(listOf(makeine, manga), listOf(makeine, inOther, manga).withoutRepeated())
    }

    @Test
    fun `dos obras del mismo catalogo que se llaman igual no son repetidas`() {
        val works = listOf(work("Another", id = "1"), work("Another", id = "2"))

        assertEquals(works, works.withoutRepeated())
    }

    @Test
    fun `el segundo nombre es uno que se pueda leer`() {
        val thai = CatalogTitle("โอเวอร์ลอร์ด", TitleType.SYNONYM)
        val french = CatalogTitle("Le Suzerain", TitleType.SYNONYM)
        val work = work(
            "Overlord"
        ).copy(titles = listOf(CatalogTitle("Overlord", TitleType.ROMAJI), thai))

        assertNull(work.secondTitle)
        assertEquals("Le Suzerain", work.copy(titles = work.titles + french).secondTitle)
    }

    @Test
    fun `una obra se ensenia con dos nombres distintos`() {
        assertEquals("Make Heroine ga Oosugiru!", makeine.mainTitle)
        assertEquals("Too Many Losing Heroines!", makeine.secondTitle)

        val sameInEnglish = work("Overlord", "OVERLORD")
        assertNull(sameInEnglish.secondTitle)
        val japanese = CatalogTitle("オーバーロード", TitleType.NATIVE)
        val withJapanese = sameInEnglish.copy(titles = sameInEnglish.titles + japanese)
        assertEquals("オーバーロード", withJapanese.secondTitle)
    }

    private fun match(title: String, vararg works: CatalogWork) =
        matchWorks(title, LIGHT_NOVEL, works.toList())

    private val LookupResult.options
        get() = (this as LookupResult.Options).works.map { it.work }

    private fun work(
        romaji: String,
        english: String? = null,
        kind: SeriesKind = LIGHT_NOVEL,
        id: String = romaji
    ) = CatalogWork(
        source = CatalogSource.ANILIST,
        externalId = id,
        kind = kind,
        titles =
            listOfNotNull(
                CatalogTitle(romaji, TitleType.ROMAJI),
                english?.let { CatalogTitle(it, TitleType.ENGLISH) }
            )
    )

    private companion object {
        val LIGHT_NOVEL = SeriesKind.LIGHT_NOVEL
    }
}
