package app.raccoontail.data.review

import android.graphics.Bitmap
import app.raccoontail.data.book.BookDetails
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.testDatabase
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.UnreadableReason
import java.io.File
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ImportRepositoryTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val review = ReviewRepository(database, Clock.System)
    private val test = TestReview(database, RuntimeEnvironment.getApplication())
    private val imports = test.imports

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `guarda la propuesta con los datos del libro`() = runBlocking {
        test.import(
            "Makeine/Makiene-V02-Vlady.epub",
            volume("Losing Heroines! [NL]", 2.0, "Make Heroine - Volumen 02", "es", "Takibi")
        )

        val book = pending().single()
        assertEquals("Losing Heroines!", book.title)
        assertEquals(2.0, book.volumeNumber)
        assertEquals(SeriesKind.LIGHT_NOVEL, book.kind)
        assertEquals("Takibi", book.author)
        assertEquals("es", book.language)
        assertEquals("Makiene-V02-Vlady.epub", book.fileName)
        assertEquals(emptyList<FileToImport>(), imports.filesToImport())
    }

    @Test
    fun `sin datos usa la carpeta y pide comprobarlo`() = runBlocking {
        test.import("Makeine/01.epub")
        test.import("02.epub")

        assertEquals(listOf("Makeine", "Novelas"), pending().map { it.title }.sorted())
        assertTrue(pending().all { it.needsCheck })
    }

    @Test
    fun `guarda la portada en la carpeta de la app`() = runBlocking {
        val cover = Bitmap.createBitmap(60, 90, Bitmap.Config.ARGB_8888)
        test.import("a.epub", BookDetails(title = "A", cover = cover))

        assertTrue(File(checkNotNull(pending().single().coverPath)).length() > 0)
    }

    @Test
    fun `una copia dice de que archivo lo es`() = runBlocking {
        test.import("a.epub", volume("Overlord", 1.0), fingerprint = "igual")
        test.import("a (1).epub", volume("Overlord", 1.0), fingerprint = "igual")

        val copies = review.entries.first().filterIsInstance<ReviewEntry.ExactCopy>()
        assertEquals(
            "a (1).epub" to "a.epub",
            copies.single().let {
                it.book.fileName to
                    it.originalName
            }
        )
    }

    @Test
    fun `un libro que no se abre entra con el motivo`() = runBlocking {
        test.find("roto.epub")
        imports.saveUnreadable(imports.filesToImport().single(), UnreadableReason.DAMAGED)

        assertEquals(UnreadableReason.DAMAGED, pending().single().unreadableReason)
    }

    @Test
    fun `si se completa un archivo a medio copiar se importa otra vez`() = runBlocking {
        test.find("a.epub", fingerprint = "a medias")
        imports.saveUnreadable(imports.filesToImport().single(), UnreadableReason.DAMAGED)

        test.find("a.epub", fingerprint = "entero", modifiedAt = 2)

        val file = imports.filesToImport().single()
        imports.saveProposal(file, volume("Overlord", 1.0))
        assertNull(pending().single().unreadableReason)
    }

    @Test
    fun `un archivo ignorado que cambia de contenido vuelve a la revision`() = runBlocking {
        val id = test.import("a.epub", volume("Overlord", 1.0))
        review.ignore(id)
        assertEquals(emptyList<FileToImport>(), imports.filesToImport())

        test.find("a.epub", fingerprint = "otro contenido", modifiedAt = 2)

        assertEquals(id, imports.filesToImport().single().id)
        assertNull(database.bookFileDao().byUri(test.uri("a.epub"))?.ignoredReason)
    }

    @Test
    fun `un archivo ignorado que se mueve sigue ignorado`() = runBlocking {
        val id = test.import("a.epub", volume("Overlord", 1.0), fingerprint = "a")
        review.ignore(id)

        test.files.markMissing(test.folderId, foundUris = emptySet())
        test.find("Otra/a.epub", fingerprint = "a")

        assertEquals(emptyList<FileToImport>(), imports.filesToImport())
        assertEquals(
            IgnoreReason.DUPLICATE,
            database.bookFileDao().byUri(test.uri("Otra/a.epub"))?.ignoredReason
        )
    }

    @Test
    fun `un archivo que ya no esta no se revisa hasta que vuelve`() = runBlocking {
        test.import("a.epub", volume("Overlord", 1.0))

        test.files.markMissing(test.folderId, foundUris = emptySet())
        assertEquals(emptyList<PendingBook>(), pending())

        test.find("a.epub")
        assertEquals("Overlord", pending().single().title)
    }

    private suspend fun pending(): List<PendingBook> = review.pending.first()
}
