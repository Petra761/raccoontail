package app.raccoontail.data.book

import android.graphics.Bitmap
import android.net.Uri
import app.raccoontail.domain.UnreadableReason
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BookDetailsReaderTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val reader = BookDetailsReader(BookOpener(RuntimeEnvironment.getApplication()))

    @Test
    fun `lee la serie, el tomo, el autor y el idioma`() {
        val book =
            details(volumeDetails("Makeine - Volumen 05", "Losing Heroines! [NL]", "5"))

        assertEquals("Makeine - Volumen 05", book.title)
        assertEquals("Losing Heroines! [NL]", book.series)
        assertEquals(5.0, book.volumeNumber)
        // El segundo es quien ilustra: Readium los da juntos.
        assertEquals("Takibi Amamori", book.author)
        assertEquals("es", book.language)
        assertTrue("Novela Ligera" in book.subjects)
        assertNull(book.cover)
    }

    @Test
    fun `lee la serie que escribe Calibre en los EPUB antiguos`() {
        val book =
            details(
                """
                <dc:title>Overlord</dc:title><dc:language>es</dc:language>
                <meta name="calibre:series" content="Overlord"/>
                <meta name="calibre:series_index" content="3.5"/>
                """
            )

        assertEquals("Overlord", book.series)
        assertEquals(3.5, book.volumeNumber)
    }

    @Test
    fun `un libro sin serie deja esos datos vacios`() {
        val book = details("<dc:title>El Principito</dc:title><dc:language>es</dc:language>")

        assertNull(book.series)
        assertNull(book.volumeNumber)
        assertNull(book.author)
    }

    @Test
    fun `lee la portada sin pasarse del tamano maximo`() {
        val cover = Bitmap.createBitmap(1200, 1800, Bitmap.Config.ARGB_8888)
        val png = ByteArrayOutputStream()
        cover.compress(Bitmap.CompressFormat.PNG, 100, png)
        val file = File(folder.root, "a.epub")
        writeTestEpub(file, cover = png.toByteArray())

        val read = read(file) as BookDetailsResult.Read

        val size = checkNotNull(read.details.cover)
        assertEquals(600 to 900, size.width to size.height)
    }

    @Test
    fun `un archivo que no es un libro esta danado`() {
        val file = File(folder.root, "a.epub").apply { writeText("a medio copiar") }

        assertEquals(BookDetailsResult.Unreadable(UnreadableReason.DAMAGED), read(file))
    }

    @Test
    fun `un archivo que no esta se intenta mas tarde`() {
        assertEquals(BookDetailsResult.TryLater, read(File(folder.root, "no-esta.epub")))
    }

    private fun details(xml: String): BookDetails {
        val file = File(folder.root, "libro.epub").also { writeTestEpub(it, xml) }
        return (read(file) as BookDetailsResult.Read).details
    }

    private fun read(file: File) = runBlocking { reader.read(Uri.fromFile(file).toString()) }
}
