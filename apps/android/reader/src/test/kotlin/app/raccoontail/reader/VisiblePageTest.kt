package app.raccoontail.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class VisiblePageTest {
    private val chapter = Url("cap1.xhtml")!!

    @Test
    fun `se entiende lo que responde la pagina`() {
        val answer =
            """{"first":120,"last":480,"position":125,"text":"Se buscan ideas","before":"Dijo: "}"""

        assertEquals(
            VisiblePage(chapter, 120, 480, 125, "Se buscan ideas", "Dijo: "),
            visiblePageFrom(answer, chapter)
        )
    }

    @Test
    fun `sin respuesta no hay pagina`() {
        assertNull(visiblePageFrom(null, chapter))
        assertNull(visiblePageFrom("null", chapter))
        assertNull(visiblePageFrom("{}", chapter))
    }

    @Test
    fun `una marca esta en una sola pagina con cualquier letra`() {
        val mark = page(first = 1000, last = 1999).toBookmark(start)

        // Con la letra pequeña, tres páginas; con la grande, seis.
        val small = listOf(page(0, 1499), page(1500, 2999), page(3000, 4000))
        val big = (0..5).map { page(it * 700, it * 700 + 699) }

        assertEquals(listOf(true, false, false), small.map { it.contains(mark) })
        assertEquals(listOf(false, true, false, false, false, false), big.map { it.contains(mark) })
    }

    @Test
    fun `cuentan el primer y el ultimo caracter de la pagina`() {
        val shown = page(100, 199)

        assertTrue(shown.contains(page(100, 100).toBookmark(start)))
        assertTrue(shown.contains(page(199, 300).toBookmark(start)))
        assertFalse(shown.contains(page(99, 99).toBookmark(start)))
        assertFalse(shown.contains(page(200, 300).toBookmark(start)))
    }

    @Test
    fun `la misma posicion en otra parte del libro no cuenta`() {
        val mark = page(100, 199).toBookmark(start)

        assertFalse(page(100, 199).copy(href = Url("cap2.xhtml")!!).contains(mark))
    }

    @Test
    fun `un sitio sin posicion de texto no esta en ninguna pagina`() {
        assertFalse(page(0, 100).contains(start))
    }

    @Test
    fun `el marcador guarda el texto para volver a el`() {
        val locator =
            VisiblePage(chapter, 120, 480, 125, "Se buscan ideas", "Dijo: ").toBookmark(start)

        assertEquals("Se buscan ideas", locator.text.highlight)
        assertEquals("Dijo: ", locator.text.before)
        // El porcentaje es el de la página.
        assertEquals(0.4, locator.locations.totalProgression)
    }

    @Test
    fun `una pagina con solo una ilustracion no tiene texto que buscar`() {
        val locator = VisiblePage(chapter, 5, 5, 5, "", "").toBookmark(start)

        assertNull(locator.text.highlight)
        assertNull(VisiblePage(chapter, 5, 5, 5, "", "").label)
    }

    @Test
    fun `el nombre es el inicio de la frase sin cortar palabras`() {
        fun label(text: String) = VisiblePage(chapter, 0, 9, 0, text, "").label

        assertEquals("—En diez minutos.", label("  —En diez\n  minutos. "))
        assertEquals(
            "Se levantó, se sacudió la falda y me tendió la mano como si nada de aquello…",
            label(
                "Se levantó, se sacudió la falda y me tendió la mano como si nada de aquello, " +
                    "absolutamente nada, hubiera pasado."
            )
        )
        // Sin espacios, como en japonés, se corta donde toca.
        assertEquals(81, label("負".repeat(200))?.length)
    }

    private val start =
        Locator(
            href = chapter,
            mediaType = MediaType.XHTML,
            locations = Locator.Locations(progression = 0.5, totalProgression = 0.4)
        )

    private fun page(first: Int, last: Int) = VisiblePage(chapter, first, last, first, "Hola", "")
}
