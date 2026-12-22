package app.raccoontail.reader

import android.net.Uri
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.book.writeTestEpub
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.util.Url
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BookNotesTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `una nota que enlaza de vuelta a su llamada se reconoce`() {
        assertEquals("[1] Nota del traductor.", note("notas.xhtml#nt1", from = "cap1.xhtml"))
    }

    @Test
    fun `una nota de varios parrafos sale entera y sin la flecha de volver`() {
        assertEquals(
            "Segunda nota.\n\nCon dos párrafos.",
            note("notas.xhtml#nt2", from = "cap1.xhtml")
        )
    }

    @Test
    fun `volver de la nota al texto no es una nota`() {
        assertNull(note("cap1.xhtml#rf1", from = "notas.xhtml"))
    }

    @Test
    fun `los enlaces a otras partes del libro no son notas`() {
        assertNull(note("cap2.xhtml", from = "cap1.xhtml"))
        assertNull(note("notas.xhtml#titulo", from = "cap1.xhtml"))
        assertNull(note("notas.xhtml#no-existe", from = "cap1.xhtml"))
        assertNull(note("no-existe.xhtml#nt1", from = "cap1.xhtml"))
    }

    private fun note(target: String, from: String): String? = runBlocking {
        val file = File(folder.root, "libro.epub").also(::writeTestEpub)
        val book = BookOpener(RuntimeEnvironment.getApplication()).open(Uri.fromFile(file))
        (book as OpenBookResult.Opened)
            .publication
            .findNote(target = Url(target)!!, from = Url(from)!!)
    }
}
