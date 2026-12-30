package app.raccoontail.data.catalog

import android.graphics.Bitmap
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.review.ApprovalRepository
import app.raccoontail.data.review.BookCorrection
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.review.SameProgress
import app.raccoontail.data.review.TestReview
import app.raccoontail.data.review.approvable
import app.raccoontail.data.review.volume
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.LookupResult
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.ScoredWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.readyBooks
import java.io.ByteArrayOutputStream
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

private const val MAX_FAILURES = 5

// Con los gráficos de verdad: los simulados dan por buena cualquier imagen.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class LookupRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val catalog = CatalogRepository(database, CoverFiles(context), Clock.System)
    private val lookups = LookupRepository(database, catalog, Clock.System)
    private val review = ReviewRepository(database, Clock.System)
    private val approvals =
        ApprovalRepository(database, SameProgress(BookOpener(context)), Clock.System)
    private val shelf = SeriesRepository(database).shelf
    private val test = TestReview(database, context)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `los tomos de una serie se consultan juntos`() = runBlocking {
        val ids = listOf(1.0, 2.0, 5.0).map { importMakeine(it) }
        test.import("x.epub", volume("COTE 2nd Year", 4.0))

        val waiting = lookups.waiting()

        assertEquals(
            setOf(ids.toSet(), setOf(pending("COTE 2nd Year").single().fileId)),
            waiting.map { (it as Lookup.Files).fileIds.toSet() }.toSet()
        )
        assertTrue(review.pending.first().all { it.lookup == LookupState.WAITING })
    }

    @Test
    fun `una coincidencia clara propone el titulo del catalogo`() = runBlocking {
        importMakeine(1.0)
        importMakeine(2.0)

        answer(LookupResult.Clear(MAKEINE))

        val group = review.entries.first().single() as ReviewEntry.SeriesGroup
        assertEquals("Make Heroine ga Oosugiru!", group.title)
        assertEquals("Too Many Losing Heroines!", group.books.first().secondTitle)
        assertEquals(listOf(1.0, 2.0), group.ready.map { it.volumeNumber })
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `las opciones quedan para que el usuario elija`() = runBlocking {
        val id = test.import("x.epub", volume("COTE 2nd Year", 4.0))

        answer(options(COTE_SECOND_YEAR))

        val book = pending("COTE 2nd Year").single()
        assertEquals(1, book.optionCount)
        assertTrue(review.approvable().isEmpty())
        assertEquals(
            listOf(COTE_SECOND_YEAR),
            catalog.optionsForFiles(listOf(id)).map { it.work }
        )
    }

    @Test
    fun `sin coincidencias se aprueba con los datos del archivo`() = runBlocking {
        test.import("x.epub", volume("Youzitsu", 4.0))

        answer(LookupResult.NoMatch)

        assertEquals("Youzitsu", review.entries.first().readyBooks.single().title)
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `la respuesta no pisa lo que el usuario corrigio`() = runBlocking {
        val id = importMakeine(1.0)
        val lookup = lookups.waiting().single()

        review.correct(id, BookCorrection("Mi título", SeriesKind.LIGHT_NOVEL, null), 1.0)
        lookups.saveResult(lookup, LookupResult.Clear(MAKEINE))

        assertEquals("Mi título", review.pending.first().single().title)
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `corregir solo el tomo no quita la obra encontrada`() = runBlocking {
        val id = importMakeine(1.0)
        answer(LookupResult.Clear(MAKEINE))
        val found = review.pending.first().single()

        review.correct(id, BookCorrection(found.title, found.kind, found.author), 3.0)

        assertEquals(found.copy(volumeNumber = 3.0), review.pending.first().single())
    }

    @Test
    fun `si ninguna opcion sirve se puede guardar el mismo titulo a mano`() = runBlocking {
        val id = test.import("x.epub", volume("COTE 2nd Year", 4.0))
        answer(options(COTE_SECOND_YEAR))
        val book = review.pending.first().single()
        val same = BookCorrection(book.title, book.kind, book.author)

        review.correct(id, same, 4.0)

        assertEquals(listOf(id), review.approvable())
        assertEquals(0, review.pending.first().single().optionCount)
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `guardar a mano un grupo con opciones tambien las quita`() = runBlocking {
        val ids =
            listOf(4.0, 5.0).map { test.import("$it.epub", volume("COTE 2nd Year", it)) }
        answer(options(COTE_SECOND_YEAR))

        review.correctAll(ids, BookCorrection("COTE 2nd Year", SeriesKind.LIGHT_NOVEL, null))

        assertEquals(ids, review.approvable())
    }

    @Test
    fun `corregir el tomo mientras espera conexion no cancela la consulta`() = runBlocking {
        val id = importMakeine(1.0)
        val book = review.pending.first().single()

        review.correct(id, BookCorrection(book.title, book.kind, book.author), 3.0)
        answer(LookupResult.Clear(MAKEINE))

        val found = review.pending.first().single()
        assertEquals(MAKEINE.mainTitle, found.title)
        assertEquals(3.0, found.volumeNumber)
    }

    @Test
    fun `la respuesta no cambia un libro ya aprobado`() = runBlocking {
        importMakeine(1.0)
        val second = importMakeine(2.0)
        val lookup = lookups.waiting().single()

        approvals.approve(review.pending.first().map { it.fileId } - second)
        lookups.saveResult(lookup, LookupResult.Clear(MAKEINE))

        assertEquals("Too Many Losing Heroines!", shelf.first().single().title)
        // El que falta sigue yendo a la misma serie, y no a otra con el título nuevo.
        val group = review.entries.first().single() as ReviewEntry.SeriesGroup
        assertEquals(shelf.first().single().id, group.seriesId)
    }

    @Test
    fun `a los cinco fallos deja de esperar`() = runBlocking {
        importMakeine(1.0)

        repeat(MAX_FAILURES - 1) { lookups.saveFailure(lookups.waiting().single()) }
        assertEquals(1, lookups.waiting().size)
        lookups.saveFailure(lookups.waiting().single())

        assertTrue(lookups.waiting().isEmpty())
        val book = review.entries.first().readyBooks.single()
        assertEquals(LookupState.FAILED, book.lookup)
    }

    @Test
    fun `una serie aprobada sin catalogo recibe una sola sugerencia`() = runBlocking {
        importMakeine(1.0)
        importMakeine(2.0)
        approvals.approve(review.approvable())
        val seriesId = shelf.first().single().id

        val lookup = lookups.waiting().single() as Lookup.Series
        assertEquals("Too Many Losing Heroines!", lookup.title)
        lookups.saveResult(lookup, LookupResult.Clear(MAKEINE))

        val suggestion = review.entries.first().single() as ReviewEntry.Suggestion
        assertEquals(seriesId, suggestion.seriesId)
        assertEquals("Make Heroine ga Oosugiru!", suggestion.workTitle)
        assertNotNull(suggestion.entryId)
        // Dos libros de la serie, pero una sola sugerencia.
        assertEquals(1, review.suggestionCount.first())
        assertEquals("Too Many Losing Heroines!", shelf.first().single().title)
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `una serie aprobada con varias opciones pide elegir`() = runBlocking {
        test.import("x.epub", volume("COTE 2nd Year", 4.0))
        approvals.approve(review.approvable())

        answer(options(COTE_SECOND_YEAR, MAKEINE))

        val suggestion = review.entries.first().single() as ReviewEntry.Suggestion
        assertNull(suggestion.entryId)
        assertNull(suggestion.workTitle)
        assertEquals(2, suggestion.optionCount)
        assertEquals(2, catalog.optionsForSeries(suggestion.seriesId).size)
    }

    @Test
    fun `un catalogo caido no insiste para siempre con una serie aprobada`() = runBlocking {
        importMakeine(1.0)
        approvals.approve(review.approvable())

        repeat(MAX_FAILURES) { lookups.saveFailure(lookups.waiting().single()) }

        assertTrue(lookups.waiting().isEmpty())
        assertTrue(review.entries.first().isEmpty())
    }

    @Test
    fun `un tomo nuevo encuentra la serie por el nombre en ingles sin consultar`() = runBlocking {
        test.import("a.epub", volume("Make Heroine ga Oosugiru!", 1.0))
        answer(LookupResult.Clear(MAKEINE))
        approvals.approve(review.approvable())

        test.import("b.epub", volume("Too Many Losing Heroines!", 2.0))

        assertTrue(lookups.waiting().isEmpty())
        val group = review.entries.first().single() as ReviewEntry.SeriesGroup
        assertEquals(shelf.first().single().id, group.seriesId)
        assertEquals(1, group.ready.size)
    }

    @Test
    fun `aprobar con obra guarda sus nombres y su autor`() = runBlocking {
        test.import("a.epub", volume("Too Many Losing Heroines!", 1.0))
        answer(LookupResult.Clear(MAKEINE.copy(authors = listOf("Takibi Amamori"))))

        approvals.approve(review.approvable())

        val series = shelf.first().single()
        assertEquals("Make Heroine ga Oosugiru!", series.title)
        assertEquals("Too Many Losing Heroines!", series.secondTitle)
        assertNotNull(series.catalogEntryId)
        assertEquals(listOf("Takibi Amamori"), database.seriesDao().authors(series.id))
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `deshacer una aprobacion conserva la obra propuesta`() = runBlocking {
        importMakeine(1.0)
        answer(LookupResult.Clear(MAKEINE))
        val before = review.entries.first()

        approvals.undo(approvals.approve(review.approvable()))

        assertEquals(before, review.entries.first())
    }

    @Test
    fun `deshacer una aprobacion sin consultar vuelve a esperar`() = runBlocking {
        importMakeine(1.0)

        approvals.undo(approvals.approve(review.approvable()))

        assertEquals(LookupState.WAITING, review.pending.first().single().lookup)
    }

    @Test
    fun `la portada del catalogo solo se pide si el archivo no trae`() = runBlocking {
        val cover = Bitmap.createBitmap(60, 90, Bitmap.Config.ARGB_8888)
        test.import("a.epub", volume("Overlord", 1.0).copy(cover = cover))
        test.import("b.epub", volume("Too Many Losing Heroines!", 1.0))
        val (overlord, makeine) = lookups.waiting().sortedBy { it.title }

        assertNull(lookups.saveResult(overlord, LookupResult.Clear(testWork("Overlord"))))
        val withoutCover = lookups.saveResult(makeine, LookupResult.Clear(MAKEINE))
        val path = catalog.saveCover(checkNotNull(withoutCover).id, jpeg(cover))

        assertEquals(path, pending("Make Heroine ga Oosugiru!").single().coverPath)
        approvals.approve(review.approvable())
        val sources =
            shelf.first().flatMap { it.volumes }.map { database.seriesDao().volume(it.id) }
        assertEquals(
            setOf(CoverSource.FILE, CoverSource.CATALOG),
            sources.map { it?.coverSource }.toSet()
        )
    }

    @Test
    fun `algo que no es una imagen no se guarda como portada`() = runBlocking {
        val saved = catalog.save(listOf(MAKEINE)).single()

        assertNull(catalog.saveCover(saved.id, "<html>".toByteArray()))
        assertNull(catalog.byId(saved.id)?.coverPath)
    }

    @Test
    fun `lo consultado se encuentra por cualquiera de sus nombres`() = runBlocking {
        catalog.save(listOf(MAKEINE, COTE_SECOND_YEAR))

        suspend fun search(text: String) =
            catalog.searchSaved(text, SeriesKind.LIGHT_NOVEL).map { it.work }
        assertEquals(listOf(MAKEINE), search("losing heroines"))
        assertEquals(listOf(COTE_SECOND_YEAR), search("Classroom of the Elite"))
        assertTrue(catalog.searchSaved("losing heroines", SeriesKind.MANGA).isEmpty())
    }

    @Test
    fun `volver a encontrar una obra no pierde los nombres que ya se sabian`() = runBlocking {
        val first = catalog.save(listOf(MAKEINE)).single()

        val again = catalog.save(listOf(MAKEINE.copy(titles = MAKEINE.titles.take(1)))).single()

        assertEquals(first.id, again.id)
        assertEquals("Too Many Losing Heroines!", again.work.secondTitle)
    }

    private suspend fun answer(result: LookupResult) =
        lookups.waiting().forEach { lookups.saveResult(it, result) }

    private fun options(vararg works: CatalogWork) =
        LookupResult.Options(works.map { ScoredWork(it, 0.5) })

    private suspend fun importMakeine(number: Double): Long =
        test.import("makeine $number.epub", volume("Too Many Losing Heroines!", number))

    private suspend fun pending(title: String): List<PendingBook> =
        review.pending.first().filter { it.title == title }

    private fun jpeg(image: Bitmap): ByteArray = ByteArrayOutputStream().also {
        image.compress(Bitmap.CompressFormat.JPEG, 90, it)
    }.toByteArray()
}
