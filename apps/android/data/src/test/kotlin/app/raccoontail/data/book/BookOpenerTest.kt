package app.raccoontail.data.book

import android.content.Context
import android.net.Uri
import java.io.File
import java.io.FileNotFoundException
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.Shadows.shadowOf

@RunWith(RobolectricTestRunner::class)
class BookOpenerTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context: Context get() = RuntimeEnvironment.getApplication()

    @Test
    fun `abre un EPUB con su titulo, capitulos e indice`() {
        val file = File(folder.root, "libro.epub").also(::writeTestEpub)

        val result = open(file) as OpenBookResult.Opened

        assertEquals("Libro de prueba", result.publication.metadata.title)
        assertEquals(3, result.publication.readingOrder.size)
        assertEquals(
            listOf("Capítulo 1", "Capítulo 2"),
            result.publication.tableOfContentsEntries().map { it.title }
        )
    }

    @Test
    fun `un archivo que no es un EPUB se rechaza`() {
        val file = File(folder.root, "falso.epub").apply { writeText("esto no es un libro") }

        assertEquals(OpenBookResult.Failed(OpenBookError.UNSUPPORTED), open(file))
    }

    @Test
    fun `un archivo que ya no existe no se puede leer`() {
        val file = File(folder.root, "borrado.epub")

        assertEquals(OpenBookResult.Failed(OpenBookError.UNREADABLE), open(file))
    }

    @Test
    fun `un archivo elegido que se borro no se puede leer`() {
        val uri = Uri.parse("content://documentos/borrado")
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw FileNotFoundException()
        }

        assertEquals(OpenBookResult.Failed(OpenBookError.UNREADABLE), open(uri))
    }

    @Test
    fun `un archivo sin permiso no se puede leer`() {
        val uri = Uri.parse("content://documentos/sin-permiso")
        shadowOf(context.contentResolver).registerInputStreamSupplier(uri) {
            throw SecurityException()
        }

        assertEquals(OpenBookResult.Failed(OpenBookError.UNREADABLE), open(uri))
    }

    private fun open(file: File): OpenBookResult = open(Uri.fromFile(file))

    private fun open(uri: Uri): OpenBookResult = runBlocking { BookOpener(context).open(uri) }
}
