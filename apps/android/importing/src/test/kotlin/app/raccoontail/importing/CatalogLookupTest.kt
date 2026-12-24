package app.raccoontail.importing

import android.graphics.Bitmap
import app.raccoontail.catalog.CatalogException
import app.raccoontail.data.catalog.COTE_SECOND_YEAR
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.LookupRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.catalog.testWork
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.review.TestReview
import app.raccoontail.data.review.volume
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PendingBook
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.hours
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class CatalogLookupTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val catalog = CatalogRepository(database, CoverFiles(context), Clock.System)
    private val lookups = LookupRepository(database, catalog, Clock.System)
    private val review = ReviewRepository(database, Clock.System)
    private val test = TestReview(database, context)
    private val covers = FakeCovers(jpeg())

    private val first = FakeCatalog(CatalogSource.ANILIST)
    private val second = FakeCatalog(CatalogSource.MANGAUPDATES)
    private val lookup =
        CatalogLookup(lookups, listOf(first, second), CoverDownloads(covers.client, catalog))

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `con una coincidencia clara no se pregunta al segundo catalogo`() = runBlocking {
        importMakeine()
        first.answer = { listOf(MAKEINE) }

        assertTrue(lookup.run())

        assertEquals(MAKEINE.mainTitle, book().title)
        assertEquals(listOf("Too Many Losing Heroines!"), first.searches)
        assertTrue(second.searches.isEmpty())
    }

    @Test
    fun `sin coincidencia clara se junta lo de los dos`() = runBlocking {
        test.import("a.epub", volume("COTE 2nd Year", 4.0))
        first.answer = { listOf(MAKEINE) }
        second.answer = {
            listOf(COTE_SECOND_YEAR.copy(source = CatalogSource.MANGAUPDATES))
        }

        assertTrue(lookup.run())

        val option = catalog.optionsForFiles(listOf(book().fileId)).single()
        assertEquals(COTE_SECOND_YEAR.mainTitle, option.work.mainTitle)
        assertEquals("COTE 2nd Year", book().title)
    }

    @Test
    fun `sin internet todo sigue esperando hasta que vuelve`() = runBlocking {
        importMakeine()
        test.import("b.epub", volume("Overlord", 1.0))
        first.answer = { throw CatalogException.NoConnection(IOException()) }
        second.answer = first.answer

        assertFalse(lookup.run())

        // No se insiste con los demás libros: tampoco habría conexión.
        assertEquals(1, first.searches.size)
        assertEquals(1, second.searches.size)
        assertTrue(review.pending.first().all { it.lookup == LookupState.WAITING })

        first.answer =
            { text -> if (text == "Overlord") listOf(testWork(text)) else listOf(MAKEINE) }
        assertTrue(lookup.run())
        assertTrue(review.pending.first().all { it.lookup == LookupState.DONE })
    }

    @Test
    fun `un catalogo caido no impide usar el otro`() = runBlocking {
        importMakeine()
        first.answer = { throw CatalogException.Failed("caído") }
        second.answer = { listOf(MAKEINE) }

        assertTrue(lookup.run())

        assertEquals(MAKEINE.mainTitle, book().title)
    }

    @Test
    fun `si no se llega a un catalogo se sigue con el otro`() = runBlocking {
        importMakeine()
        test.import("b.epub", volume("Overlord", 1.0))
        first.answer = { throw CatalogException.NoConnection(IOException()) }
        second.answer = { text -> if (text == "Overlord") listOf(testWork(text)) else emptyList() }

        assertFalse(lookup.run())

        assertEquals(1, first.searches.size)
        assertEquals(
            mapOf(
                "Overlord" to LookupState.DONE,
                "Too Many Losing Heroines!" to LookupState.WAITING
            ),
            review.pending.first().associate { it.title to it.lookup }
        )
    }

    @Test
    fun `si un catalogo falla y el otro no lo encuentra, se intenta despues`() = runBlocking {
        importMakeine()
        first.answer = { throw CatalogException.Failed("caído") }

        repeat(4) { assertFalse(lookup.run()) }
        assertEquals(LookupState.WAITING, book().lookup)

        // Al quinto fallo se deja de insistir.
        lookup.run()
        assertEquals(LookupState.FAILED, book().lookup)
        assertTrue(lookup.run())
    }

    @Test
    fun `si un libro falla, los demas siguen`() = runBlocking {
        importMakeine()
        test.import("b.epub", volume("Overlord", 1.0))
        first.answer = { text ->
            if (text == "Overlord") throw CatalogException.Failed("caído") else listOf(MAKEINE)
        }

        assertFalse(lookup.run())

        assertEquals(
            mapOf("Overlord" to LookupState.WAITING, MAKEINE.mainTitle to LookupState.DONE),
            review.pending.first().associate { it.title to it.lookup }
        )
    }

    @Test
    fun `si el catalogo pide esperar un poco se espera y se repite`() = runBlocking {
        importMakeine()
        var isBusy = true
        first.answer = {
            if (isBusy) {
                isBusy = false
                throw CatalogException.Busy(1.milliseconds)
            }
            listOf(MAKEINE)
        }

        assertTrue(lookup.run())

        assertEquals(MAKEINE.mainTitle, book().title)
        assertTrue(second.searches.isEmpty())
    }

    @Test
    fun `si el catalogo pide esperar mucho no se le insiste ni cuenta como fallo`() = runBlocking {
        importMakeine()
        test.import("b.epub", volume("Overlord", 1.0))
        first.answer = { throw CatalogException.Busy(1.hours) }

        repeat(6) { assertFalse(lookup.run()) }

        assertEquals(6, first.searches.size)
        assertTrue(review.pending.first().all { it.lookup == LookupState.WAITING })
    }

    @Test
    fun `los libros que llegan mientras se consulta tambien salen`() = runBlocking {
        importMakeine()
        first.answer = { text ->
            if (text != "Overlord") {
                runBlocking { test.import("b.epub", volume("Overlord", 1.0)) }
                listOf(MAKEINE)
            } else {
                listOf(testWork("Overlord"))
            }
        }

        assertTrue(lookup.run())

        assertTrue(review.pending.first().all { it.lookup == LookupState.DONE })
    }

    @Test
    fun `la portada solo se descarga si el archivo no trae la suya`() = runBlocking {
        val own = volume("Overlord", 1.0).copy(cover = image())
        test.import("a.epub", own)
        first.answer = { text -> listOf(testWork(text)) }

        lookup.run()
        assertEquals(0, covers.downloads)

        importMakeine()
        lookup.run()
        assertEquals(1, covers.downloads)
        assertTrue(review.pending.first().all { it.coverPath != null })
    }

    @Test
    fun `sin la portada el libro queda identificado igual`() = runBlocking {
        importMakeine()
        first.answer = { listOf(MAKEINE) }
        val broken = FakeCovers("<html>".toByteArray())

        val done =
            CatalogLookup(lookups, listOf(first), CoverDownloads(broken.client, catalog)).run()

        assertTrue(done)
        assertNotNull(book().catalogEntryId)
    }

    private suspend fun importMakeine() =
        test.import("a makeine.epub", volume("Too Many Losing Heroines!", 1.0))

    private suspend fun book(): PendingBook = review.pending.first().single()
}

internal fun image(): Bitmap = Bitmap.createBitmap(60, 90, Bitmap.Config.ARGB_8888)

internal fun jpeg(): ByteArray = ByteArrayOutputStream().also {
    image().compress(Bitmap.CompressFormat.JPEG, 90, it)
}.toByteArray()
