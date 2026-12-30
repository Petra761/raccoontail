package app.raccoontail.reader

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.book.testBookFinder
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.data.reading.ReaderSettingsRepository
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.reading.testBookmarks
import app.raccoontail.data.reading.testReadingPositions
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlin.time.TestTimeSource
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.job
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import kotlinx.coroutines.yield
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val OLD_URI = "content://carpeta/direccion-anterior"

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReaderViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val voice = FakeVoiceControl()

    /** Lectores que abrió la prueba, para cerrarlos al terminar. */
    private val openedReaders = mutableListOf<ReaderViewModel>()

    private val bookUri by lazy {
        Uri.fromFile(File(folder.root, "libro.epub").also(::writeTestEpub)).toString()
    }

    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val positions =
        testReadingPositions(RuntimeEnvironment.getApplication(), database = database)

    private val statuses = ReadingStatusRepository(database, Clock.System)
    private val bookmarks = testBookmarks(RuntimeEnvironment.getApplication(), database)
    private val settings by lazy {
        ReaderSettingsRepository(
            PreferenceDataStoreFactory.create { File(folder.root, "reader.preferences_pb") }
        )
    }
    private val time = TestTimeSource()
    private val finder = testBookFinder(RuntimeEnvironment.getApplication(), database)
    private val upcomingBook =
        UpcomingBook(finder, BookOpener(RuntimeEnvironment.getApplication()))

    @Test
    fun `avisa cuando se ve la primera pagina`() = readerTest {
        val viewModel = openBook()
        // Readium dice cuál es antes de dibujarla.
        viewModel.onPageChanged(page("cap1.xhtml", 0.0))
        assertFalse(viewModel.isReady.value)

        viewModel.onFirstPageShown()

        assertTrue(viewModel.isReady.value)
    }

    @Test
    fun `tambien avisa si el libro no se puede abrir`() = readerTest {
        val viewModel = newReader("file:///no/existe.epub")

        withTimeout(5.seconds) { viewModel.isReady.first { it } }

        assertTrue(viewModel.uiState.value is ReaderUiState.Failed)
    }

    @Test
    fun `un libro preparado antes se abre igual`() = readerTest {
        upcomingBook.prepare(bookUri)

        assertEquals("Libro de prueba", openBook().reading().title)
    }

    @Test
    fun `un libro que fallo al prepararlo se vuelve a intentar`() = readerTest {
        val file = File(folder.root, "tarde.epub")
        val uri = Uri.fromFile(file).toString()
        upcomingBook.prepare(uri)
        // Lo que tarda en fallar.
        delay(1.seconds)
        writeTestEpub(file)

        upcomingBook.prepare(uri)

        assertTrue(upcomingBook.open(uri) is OpenBookResult.Opened)
    }

    @Test
    fun `lo preparado se olvida si al final no se lee`() = readerTest {
        val file = File(folder.root, "se-borra.epub").also(::writeTestEpub)
        val uri = Uri.fromFile(file).toString()
        upcomingBook.prepare(uri)
        delay(1.seconds)
        upcomingBook.forget()
        file.delete()

        assertTrue(upcomingBook.open(uri) is OpenBookResult.Failed)
    }

    @Test
    fun `al saltar se puede volver a la pagina anterior`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))

        viewModel.onJump()
        viewModel.onPageChanged(page("notas.xhtml", 0.0))

        assertEquals(page("cap1.xhtml", 0.5), viewModel.reading().returnTo)
    }

    @Test
    fun `tras varios saltos seguidos se vuelve a la pagina de lectura`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()
        viewModel.onPageChanged(page("notas.xhtml", 0.0))

        viewModel.onJump()
        viewModel.onPageChanged(page("cap2.xhtml", 0.0))

        assertEquals(page("cap1.xhtml", 0.5), viewModel.reading().returnTo)
    }

    @Test
    fun `el boton de volver se quita al seguir leyendo en el sitio nuevo`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()
        viewModel.onPageChanged(page("cap2.xhtml", 0.0))

        repeat(PAGES_BEFORE_FORGETTING - 1) {
            viewModel.turnTo(page("cap2.xhtml", (it + 1) / 10.0))
        }
        assertNotNull(viewModel.reading().returnTo)

        viewModel.turnTo(page("cap2.xhtml", 0.9))
        assertNull(viewModel.reading().returnTo)
    }

    @Test
    fun `en cascada un solo gesto avisa muchas veces y cuenta como uno`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()

        viewModel.onBrowsed()
        repeat(20) { viewModel.onPageChanged(page("cap2.xhtml", it / 100.0)) }

        assertNotNull(viewModel.reading().returnTo)
    }

    @Test
    fun `quitar el separador lo olvida tambien al reabrir`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()
        while (positions.returnPosition(bookUri) == null) delay(10)

        viewModel.onReturnDismissed()

        assertNull(viewModel.reading().returnTo)
        withTimeout(5.seconds) { while (positions.returnPosition(bookUri) != null) delay(10) }
        assertNull(openBook().reading().returnTo)
    }

    @Test
    fun `la barra sabe que parte es cada punto y lleva a el`() = readerTest {
        val viewModel = openBook()
        val sections = viewModel.waitUntil { it.fileStarts.isNotEmpty() }.sections

        // El libro de prueba tiene tres archivos cortos: cada uno ocupa un tercio.
        assertEquals("Capítulo 1", sections.titleAt(0.1f))
        assertEquals("Capítulo 2", sections.titleAt(0.5f))
        assertEquals(Url("cap2.xhtml"), viewModel.locatorAt(0.5f)?.href)
        assertEquals(Url("cap1.xhtml"), viewModel.locatorAt(0f)?.href)
        assertEquals(Url("notas.xhtml"), viewModel.locatorAt(1f)?.href)
    }

    @Test
    fun `la pagina para volver sigue ahi al reabrir el libro`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()
        // Se guarda en segundo plano: se espera a que termine.
        while (positions.returnPosition(bookUri) == null) delay(10)

        assertEquals(page("cap1.xhtml", 0.5), openBook().reading().returnTo)
    }

    @Test
    fun `tocar una nota la muestra sin moverse de la pagina`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))

        assertEquals(true, viewModel.showNote(Url("notas.xhtml#nt1")!!, footnote = null))

        assertEquals("[1] Nota del traductor.", viewModel.reading().note?.text)
        assertNull(viewModel.reading().returnTo)
        viewModel.onNoteClosed()
        assertNull(viewModel.reading().note)
    }

    @Test
    fun `mientras hay voz la pagina visible no se guarda y al apagarla si`() = readerTest {
        val viewModel = openBook()
        val voicePage = page("cap1.xhtml", 0.2)
        positions.savePosition(bookUri, voicePage)
        viewModel.voiceReads(voicePage)
        viewModel.onBrowsed()
        viewModel.onPageChanged(page("cap2.xhtml", 0.5))
        // Deja que el lector guarde, si fuera a hacerlo.
        yield()
        assertEquals(voicePage, positions.position(bookUri))

        voice.state.value = VoiceState()

        while (positions.position(bookUri) == voicePage) delay(10)
        assertEquals(page("cap2.xhtml", 0.5), positions.position(bookUri))
    }

    @Test
    fun `al hojear las paginas dejan de seguir a la voz hasta volver a ella`() = readerTest {
        val viewModel = openBook()
        viewModel.voiceReads(page("cap1.xhtml", 0.2))
        assertEquals(true, viewModel.reading().followingVoice)

        viewModel.onBrowsed()
        assertEquals(false, viewModel.reading().followingVoice)

        viewModel.onGoToVoice()
        assertEquals(true, viewModel.reading().followingVoice)
    }

    @Test
    fun `saltar con la voz sonando no la mueve ni ofrece el otro boton de volver`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.2))
        viewModel.voiceReads(page("cap1.xhtml", 0.2))

        viewModel.onJump()

        assertEquals(false, viewModel.reading().followingVoice)
        assertNull(viewModel.reading().returnTo)
        assertEquals(emptyList<Locator?>(), voice.openedFrom)
    }

    @Test
    fun `la voz de otro libro no aparece en este`() = readerTest {
        val viewModel = openBook()

        voice.reads("content://otro", page("cap1.xhtml", 0.2))
        // Deja que el lector reciba el aviso antes de comprobar que lo ignora.
        yield()

        assertNull(viewModel.reading().voice)
    }

    @Test
    fun `leer desde aqui lleva la voz a la pagina y vuelve a seguirla`() = readerTest {
        val viewModel = openBook()
        viewModel.voiceReads(page("cap1.xhtml", 0.2))
        viewModel.onBrowsed()

        viewModel.onListen(from = page("cap2.xhtml", 0.5))

        assertEquals(listOf(page("cap2.xhtml", 0.5)), voice.openedFrom)
        assertEquals(true, viewModel.reading().followingVoice)
    }

    @Test
    fun `un libro que se mudo se abre con su direccion anterior`() = readerTest {
        moveBookFrom(OLD_URI)

        val viewModel = openBook(OLD_URI)

        assertEquals("Libro de prueba", viewModel.reading().title)
    }

    @Test
    fun `la voz se reconoce aunque empezara con otra direccion del libro`() = readerTest {
        moveBookFrom(OLD_URI)
        val viewModel = openBook()

        voice.reads(OLD_URI, page("cap1.xhtml", 0.2))

        // Sin esto, la voz sonaría sin controles y las dos guardarían su página.
        withTimeout(5.seconds) {
            while (viewModel.reading().voice == null) delay(10)
        }
    }

    @Test
    fun `los colores del tomo llegan sin volver a abrir el libro`() = readerTest {
        val volumeId = addToShelf()
        val viewModel = openBook()
        val publication = viewModel.reading().publication
        assertNull(viewModel.reading().inLibrary?.volume?.spineColor)

        database.seriesDao().saveSpineColor(volumeId, coverPath = null, color = 0xB8436A, null)

        withTimeout(5.seconds) {
            while (viewModel.reading().inLibrary?.volume?.spineColor != 0xB8436A) delay(10)
        }
        assertSame(publication, viewModel.reading().publication)
    }

    @Test
    fun `un archivo suelto se lee sin tomo`() = readerTest {
        assertNull(openBook().reading().inLibrary)
    }

    @Test
    fun `cambiar la apariencia se ve sin volver a abrir el libro`() = readerTest {
        val viewModel = openBook()
        val publication = viewModel.reading().publication

        viewModel.onSettingsChanged(ReaderSettings(fontSize = 130, scroll = true))

        assertEquals(130, viewModel.reading().settings.fontSize)
        assertSame(publication, viewModel.reading().publication)
        // Se guarda para todos los libros.
        withTimeout(5.seconds) { settings.settings.first { it.scroll } }
        assertEquals(130, openBook().reading().settings.fontSize)
    }

    @Test
    fun `la cinta marca la pagina y otro toque la desmarca`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        val shown = visible("cap1.xhtml", 100, 199)
        viewModel.onPageMeasured(shown)
        assertEquals(false, viewModel.reading().isPageMarked)

        viewModel.onRibbonTapped(shown)
        val marked = viewModel.waitUntil { it.isPageMarked }
        assertEquals("Había una vez", marked.bookmarks.single().label)

        viewModel.onRibbonTapped(shown)
        assertEquals(0, viewModel.waitUntil { !it.isPageMarked }.bookmarks.size)
    }

    @Test
    fun `desmarcar quita todos los que caen en la pagina`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        // Con la letra grande eran tres páginas.
        for (first in listOf(100, 200, 300)) {
            viewModel.onRibbonTapped(visible("cap1.xhtml", first, first + 99))
            viewModel.waitUntil { it.bookmarks.size == first / 100 }
        }

        viewModel.onRibbonTapped(visible("cap1.xhtml", 0, 299))

        assertEquals(1, viewModel.waitUntil { it.bookmarks.size < 3 }.bookmarks.size)
    }

    @Test
    fun `un marcador borrado se recupera`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onRibbonTapped(visible("cap1.xhtml", 100, 199))
        val bookmark = viewModel.waitUntil { it.bookmarks.isNotEmpty() }.bookmarks.single()

        viewModel.onBookmarkDeleted(bookmark)
        viewModel.waitUntil { it.bookmarks.isEmpty() }
        viewModel.onBookmarkRestored(bookmark)

        assertEquals(listOf(bookmark), viewModel.waitUntil { it.bookmarks.isNotEmpty() }.bookmarks)
    }

    @Test
    fun `los marcadores siguen ahi al reabrir el libro`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onRibbonTapped(visible("cap1.xhtml", 100, 199))
        viewModel.waitUntil { it.bookmarks.isNotEmpty() }

        assertEquals(1, openBook().waitUntil { it.bookmarks.isNotEmpty() }.bookmarks.size)
    }

    @Test
    fun `leer dos minutos pone el tomo en lectura`() = readerTest {
        val volumeId = addToShelf()
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.0))

        repeat(4) {
            viewModel.turnTo(page("cap1.xhtml", (it + 1) / 10.0))
            time += 40.seconds
        }

        waitForStatus(volumeId, ReadingStatus.READING)
    }

    @Test
    fun `abrir un libro no cuenta como pasar pagina`() = readerTest {
        positions.savePosition(bookUri, page("cap1.xhtml", 0.5))
        val viewModel = openBook()

        // Al abrir, el lector avisa de la página en la que se quedó.
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        time += 40.seconds
        viewModel.turnTo(page("cap1.xhtml", 0.6))
        time += 10.seconds
        viewModel.onHidden()

        waitForActiveReading(10_000)
    }

    @Test
    fun `con la voz encendida el lector no cuenta tiempo`() = readerTest {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.1))
        viewModel.turnTo(page("cap1.xhtml", 0.2))
        time += 10.seconds
        viewModel.voiceReads(page("cap1.xhtml", 0.2))
        waitForActiveReading(10_000)

        time += 40.seconds
        viewModel.turnTo(page("cap1.xhtml", 0.3))
        viewModel.onHidden()
        yield()

        waitForActiveReading(10_000)
    }

    @Test
    fun `llegar a la ultima pagina termina un tomo en lectura`() = readerTest {
        val volumeId = addToShelf(ReadingStatus.READING)
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap2.xhtml", 0.5))

        viewModel.turnTo(page("cap2.xhtml", 1.0))
        viewModel.onEndShown(page("cap2.xhtml", 1.0))

        waitForStatus(volumeId, ReadingStatus.FINISHED)
    }

    @Test
    fun `saltar a la ultima pagina no termina el tomo hasta que se sigue leyendo ahi`() =
        readerTest {
            val volumeId = addToShelf(ReadingStatus.READING)
            val viewModel = openBook()
            viewModel.onPageChanged(page("cap1.xhtml", 0.5))

            viewModel.onJump()
            viewModel.onPageChanged(page("cap2.xhtml", 1.0))
            viewModel.onEndShown(page("cap2.xhtml", 1.0))
            // Lo que se guarda después ya tuvo tiempo de cambiar el estado.
            while (positions.position(bookUri) != page("cap2.xhtml", 1.0)) delay(10)
            delay(100)
            val volume = database.seriesDao().volume(volumeId)
            assertEquals(ReadingStatus.READING, volume?.readingStatus)

            // Vuelve atrás a leer de verdad y llega otra vez al final.
            viewModel.onEndShown(null)
            for (part in listOf(0.2, 0.4, 0.6, 0.8, 1.0)) {
                viewModel.turnTo(page("cap2.xhtml", part))
            }
            viewModel.onEndShown(page("cap2.xhtml", 1.0))
            waitForStatus(volumeId, ReadingStatus.FINISHED)
        }

    @Test
    fun `mirar el final con la voz encendida no termina el tomo al apagarla`() = readerTest {
        val volumeId = addToShelf(ReadingStatus.READING)
        val viewModel = openBook()
        viewModel.turnTo(page("cap1.xhtml", 0.2))
        viewModel.voiceReads(page("cap1.xhtml", 0.3))

        viewModel.onJump()
        viewModel.onPageChanged(page("cap2.xhtml", 1.0))
        viewModel.onEndShown(page("cap2.xhtml", 1.0))
        voice.state.value = VoiceState()

        // Se puede volver a donde iba la voz.
        val reading = viewModel.waitUntil { it.voice == null && it.returnTo != null }
        assertEquals(page("cap1.xhtml", 0.3), reading.returnTo)
        while (positions.position(bookUri) != page("cap2.xhtml", 1.0)) delay(10)
        delay(100)
        assertEquals(ReadingStatus.READING, database.seriesDao().volume(volumeId)?.readingStatus)
    }

    @Test
    fun `tras volver a la voz apagarla no ofrece volver`() = readerTest {
        val viewModel = openBook()
        viewModel.voiceReads(page("cap1.xhtml", 0.3))
        viewModel.onJump()
        viewModel.onPageChanged(page("cap2.xhtml", 0.5))

        viewModel.onGoToVoice()
        viewModel.onPageChanged(page("cap1.xhtml", 0.3))
        voice.state.value = VoiceState()

        assertNull(viewModel.waitUntil { it.voice == null }.returnTo)
    }

    @Test
    fun `al pasar de la ultima pagina el tomo ya consta como terminado`() = readerTest {
        val volumeId = addToShelf(ReadingStatus.PENDING)
        val viewModel = openBook()
        viewModel.turnTo(page("cap2.xhtml", 0.5))
        time += 1.minutes
        // El segundo minuto, con el que cuenta como empezado, se cumple en la última página.
        viewModel.turnTo(page("cap2.xhtml", 1.0))
        viewModel.onEndShown(page("cap2.xhtml", 1.0))
        time += 1.minutes

        assertEquals(volumeId, viewModel.finishedVolume())

        assertEquals(ReadingStatus.FINISHED, database.seriesDao().volume(volumeId)?.readingStatus)
    }

    @Test
    fun `un archivo suelto no tiene tomo que terminar`() = readerTest {
        val viewModel = openBook()

        assertNull(viewModel.finishedVolume())
    }

    @Test
    fun `ajustar la pagina al abrir no cuenta como pasarla`() = readerTest {
        val volumeId = addToShelf(ReadingStatus.READING)
        // Con otro tamaño de letra o con el celular girado, la misma página empieza antes.
        positions.savePosition(bookUri, page("cap2.xhtml", 0.9))
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap2.xhtml", 0.9))

        viewModel.onPageChanged(page("cap2.xhtml", 0.8))
        viewModel.onEndShown(page("cap2.xhtml", 0.8))
        // Lo que se guarda después ya tuvo tiempo de cambiar el estado.
        while (positions.position(bookUri) != page("cap2.xhtml", 0.8)) delay(10)
        delay(100)

        assertEquals(ReadingStatus.READING, database.seriesDao().volume(volumeId)?.readingStatus)
    }

    @Test
    fun `abrir un libro por su ultima pagina no lo termina`() = readerTest {
        val volumeId = addToShelf(ReadingStatus.READING)
        val viewModel = openBook()

        viewModel.onPageChanged(page("cap2.xhtml", 1.0))
        viewModel.onEndShown(page("cap2.xhtml", 1.0))
        // Se vuelve atrás: el aviso de que ya no es la última página llega después.
        viewModel.onPageChanged(page("cap2.xhtml", 0.5))
        viewModel.onEndShown(null)
        yield()

        assertEquals(ReadingStatus.READING, database.seriesDao().volume(volumeId)?.readingStatus)
    }

    /** El usuario pasa a [page] con un gesto. */
    private fun ReaderViewModel.turnTo(page: Locator) {
        onBrowsed()
        onPageChanged(page)
    }

    /** Pone el libro en el estante. Devuelve su tomo. */
    private suspend fun addToShelf(status: ReadingStatus = ReadingStatus.PENDING): Long {
        val series = database.seriesDao()
        val now = Instant.fromEpochSeconds(1)
        val seriesId =
            series.insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Serie",
                    createdAt = now
                )
            )
        val volumeId =
            series.insert(
                VolumeEntity(
                    seriesId = seriesId,
                    number = 1.0,
                    readingStatus = status,
                    createdAt = now
                )
            )
        // Guardar una posición es lo que registra el archivo.
        positions.savePosition(bookUri, page("cap1.xhtml", 0.0))
        val fileId = checkNotNull(database.bookFileDao().byUri(bookUri)).id
        database.bookFileDao().updateVolume(fileId, volumeId)
        return volumeId
    }

    private suspend fun waitForStatus(volumeId: Long, status: ReadingStatus) =
        withTimeout(5.seconds) {
            while (database.seriesDao().volume(volumeId)?.readingStatus != status) delay(10)
        }

    private suspend fun waitForActiveReading(milliseconds: Long) = withTimeout(5.seconds) {
        while (activeReading() != milliseconds) delay(10)
    }

    private suspend fun activeReading(): Long? = database.bookFileDao().byUri(bookUri)?.let {
        database.readingProgressDao().byFile(it.id)?.activeReadingMs
    }

    /** Deja registrado que el libro estaba en [oldUri] y ahora está en [bookUri]. */
    private suspend fun moveBookFrom(oldUri: String) {
        val file =
            BookFileEntity(
                documentUri = oldUri,
                relativePath = "libro.epub",
                fileName = "libro.epub",
                format = BookFormat.EPUB,
                sizeBytes = 1,
                lastModifiedAt = Instant.fromEpochSeconds(1),
                addedAt = Instant.fromEpochSeconds(1)
            )
        val files = database.bookFileDao()
        files.move(file.copy(id = files.insert(file)), newUri = bookUri)
    }

    /**
     * Ejecuta la prueba y el lector en un mismo hilo, como en la app, donde todo pasa por el
     * hilo principal. En hilos distintos, uno puede pisar lo que acaba de guardar el otro.
     */
    private fun readerTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            test()
        } finally {
            // Espera a que acaben de guardar: aún necesitan el hilo principal.
            openedReaders.forEach { it.viewModelScope.coroutineContext.job.cancelAndJoin() }
            Dispatchers.resetMain()
        }
    }

    /** Pone la voz en [sentence] y espera a que el lector se entere. */
    private suspend fun ReaderViewModel.voiceReads(sentence: Locator) {
        voice.reads(bookUri, sentence)
        uiState.first { (it as? ReaderUiState.Reading)?.voice != null }
    }

    private suspend fun openBook(uri: String = bookUri): ReaderViewModel =
        newReader(uri).also { it.reading() }

    private fun newReader(uri: String): ReaderViewModel {
        val viewModel =
            ReaderViewModel(
                uri,
                finder,
                upcomingBook,
                positions,
                statuses,
                SeriesRepository(database),
                bookmarks,
                settings,
                voice,
                time
            )
        openedReaders += viewModel
        return viewModel
    }

    /** Espera a que el libro esté abierto y devuelve lo que muestra la pantalla. */
    private suspend fun ReaderViewModel.reading(): ReaderUiState.Reading =
        uiState.filterIsInstance<ReaderUiState.Reading>().first()

    /** Espera a que el lector muestre lo que dice [condition]. */
    private suspend fun ReaderViewModel.waitUntil(
        condition: (ReaderUiState.Reading) -> Boolean
    ): ReaderUiState.Reading = withTimeout(5.seconds) {
        uiState.filterIsInstance<ReaderUiState.Reading>().first(condition)
    }

    private fun visible(file: String, first: Int, last: Int) =
        VisiblePage(Url(file)!!, first, last, first, "Había una vez", before = "")

    private fun page(file: String, progression: Double) = Locator(
        href = Url(file)!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(progression = progression)
    )
}

/** Voz de mentira: la prueba decide qué está leyendo. */
private class FakeVoiceControl : VoiceControl {
    override val state = MutableStateFlow(VoiceState())
    override val failures = MutableSharedFlow<VoiceFailure>()

    /** Desde dónde se pidió leer, en orden. */
    val openedFrom = mutableListOf<Locator?>()

    fun reads(bookUri: String, sentence: Locator) {
        state.value = VoiceState(bookUri = bookUri, sentence = sentence, playing = true)
    }

    override fun open(bookUri: String, from: Locator?) {
        openedFrom += from
    }

    override fun playPause() = Unit

    override fun nextSpeed() = Unit

    override fun stop() = Unit

    override fun disconnect() = Unit
}
