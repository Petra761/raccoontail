package app.raccoontail.data.book

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.LocalizedString
import org.readium.r2.shared.publication.Manifest
import org.readium.r2.shared.publication.Metadata
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class TableOfContentsTest {
    @Test
    fun `los subcapitulos quedan detras de su capitulo y con su nivel`() {
        val entries = book().tableOfContentsEntries()

        assertEquals(listOf("Capítulo 1", "Parte 2", "Epílogo"), entries.map { it.title })
        assertEquals(listOf(0, 1, 0), entries.map { it.level })
        assertEquals(listOf(1, 3, 4), entries.map { it.readingOrderIndex })
    }

    @Test
    fun `una entrada sin titulo usa el nombre de su archivo`() {
        val entries = book(toc = listOf(link("cap1.xhtml"))).tableOfContentsEntries()

        assertEquals("cap1.xhtml", entries.single().title)
    }

    @Test
    fun `un libro sin indice da una lista vacia`() {
        assertTrue(book(toc = emptyList()).tableOfContentsEntries().isEmpty())
    }

    @Test
    fun `el capitulo actual es el ultimo que empezo`() {
        val entries = book().tableOfContentsEntries()

        assertEquals(0, currentEntryIndex(entries, readingOrderIndex = 1))
        // El archivo 2 es una ilustración sin entrada propia: sigue en el capítulo 1.
        assertEquals(0, currentEntryIndex(entries, readingOrderIndex = 2))
        assertEquals(1, currentEntryIndex(entries, readingOrderIndex = 3))
    }

    @Test
    fun `antes del primer capitulo no hay capitulo actual`() {
        val entries = book().tableOfContentsEntries()

        assertNull(currentEntryIndex(entries, readingOrderIndex = 0))
        assertNull(currentEntryIndex(entries, readingOrderIndex = null))
    }

    /** Libro de cinco archivos: portada, capítulo, ilustración, parte y epílogo. */
    private fun book(
        toc: List<Link> =
            listOf(
                link(
                    "cap1.xhtml",
                    title = "Capítulo 1",
                    children = listOf(link("parte2.xhtml#inicio", title = "Parte 2"))
                ),
                link("epilogo.xhtml", title = "Epílogo")
            )
    ) = Publication(
        Manifest(
            metadata = Metadata(localizedTitle = LocalizedString("Libro de prueba")),
            readingOrder =
                listOf("portada", "cap1", "ilustracion", "parte2", "epilogo")
                    .map { name -> link("$name.xhtml") },
            tableOfContents = toc
        )
    )

    private fun link(href: String, title: String? = null, children: List<Link> = emptyList()) =
        Link(
            href = Url(href)!!,
            mediaType = MediaType.XHTML,
            title = title,
            children = children
        )
}
