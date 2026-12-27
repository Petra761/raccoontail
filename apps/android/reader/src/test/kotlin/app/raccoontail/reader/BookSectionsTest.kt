package app.raccoontail.reader

import app.raccoontail.data.book.TocEntry
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.util.Url
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BookSectionsTest {
    @Test
    fun `cada parte ocupa lo que ocupa en el libro`() {
        val sections =
            bookSections(
                toc = listOf(entry("Prólogo", 0), entry("Capítulo 1", 1), entry("Capítulo 2", 3)),
                fileStarts = fileStarts(listOf(10, 20, 20, 50))
            )

        assertEquals(
            listOf(
                BookSection("Prólogo", 0, 0f, 0.1f),
                BookSection("Capítulo 1", 0, 0.1f, 0.5f),
                BookSection("Capítulo 2", 0, 0.5f, 1f)
            ),
            sections
        )
    }

    @Test
    fun `lo que va antes de la primera entrada no tiene nombre`() {
        val sections = bookSections(listOf(entry("Capítulo 1", 1)), fileStarts(listOf(25, 75)))

        assertEquals(
            listOf(BookSection(null, 0, 0f, 0.25f), BookSection("Capítulo 1", 0, 0.25f, 1f)),
            sections
        )
        assertNull(sections.titleAt(0.1f))
        assertEquals("Capítulo 1", sections.titleAt(0.25f))
    }

    @Test
    fun `dos entradas en el mismo archivo cuentan como la primera`() {
        val sections =
            bookSections(
                listOf(entry("Parte 1", 0), entry("Capítulo 1", 0, level = 1), entry("Fin", 1)),
                fileStarts(listOf(50, 50))
            )

        assertEquals(listOf("Parte 1", "Fin"), sections.map { it.title })
    }

    @Test
    fun `sin indice hay una sola parte`() {
        val whole = listOf(BookSection(null, 0, 0f, 1f))

        assertEquals(whole, bookSections(emptyList(), fileStarts(listOf(10, 20))))
        assertEquals(
            whole,
            bookSections(listOf(entry("Capítulo 1", null)), fileStarts(listOf(10, 20)))
        )
        // Mientras no se sabe cuánto ocupa cada archivo.
        assertEquals(whole, bookSections(listOf(entry("Capítulo 1", 0)), fileStarts(emptyList())))
    }

    @Test
    fun `el nombre es el del subcapitulo y las porciones, las de los capitulos`() {
        val sections =
            bookSections(
                listOf(
                    entry("Capítulo 1", 0),
                    entry("Por la tarde", 1, level = 1),
                    entry("Capítulo 2", 2)
                ),
                fileStarts(listOf(20, 30, 50))
            )

        assertEquals("Por la tarde", sections.titleAt(0.3f))
        assertEquals("Capítulo 2", sections.titleAt(1f))
        assertEquals(listOf(0f..0.5f, 0.5f..1f), segments(sections, smallest = 0.02f))
    }

    @Test
    fun `si todo cuelga de una sola entrada se reparte por las de dentro`() {
        val sections =
            bookSections(
                listOf(
                    entry("El libro", 0),
                    entry("Capítulo 1", 1, level = 1),
                    entry("Capítulo 2", 2, level = 1)
                ),
                fileStarts(listOf(20, 30, 50))
            )

        assertEquals(listOf(0f..0.2f, 0.2f..0.5f, 0.5f..1f), segments(sections, 0.02f))
    }

    @Test
    fun `las cortas seguidas se juntan en una porcion`() {
        val sections = parts(0f, 0.01f, 0.02f, 0.03f, 0.5f, 1f)

        assertEquals(listOf(0f..0.03f, 0.03f..0.5f, 0.5f..1f), segments(sections, 0.02f))
    }

    @Test
    fun `una corta suelta se une a su vecina`() {
        // En medio, a la que sigue. Al final, a la anterior.
        assertEquals(
            listOf(0f..0.4f, 0.4f..1f),
            segments(parts(0f, 0.4f, 0.41f, 0.99f, 1f), 0.02f)
        )
    }

    @Test
    fun `las porciones cubren el libro sin huecos`() {
        val starts = (0..40).map { (it / 40f) * (it / 40f) }
        val segments = segments(parts(*starts.toFloatArray()), 0.02f)

        assertEquals(0f, segments.first().start)
        assertEquals(1f, segments.last().endInclusive)
        segments.zipWithNext { one, next -> assertEquals(one.endInclusive, next.start) }
    }

    /** Partes entre cada dos de [edges]. */
    private fun parts(vararg edges: Float) =
        edges.toList().zipWithNext { start, end -> BookSection("Parte", 0, start, end) }

    private fun entry(title: String, file: Int?, level: Int = 0) =
        TocEntry(title, level, file, Link(Url("cap.xhtml")!!))
}
