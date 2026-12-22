package app.raccoontail.reader

import android.net.Uri
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.testBookFinder
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.testReadingPositions
import app.raccoontail.domain.BookFormat
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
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

        repeat(PAGES_BEFORE_FORGETTING - 1) {
            viewModel.onPageChanged(page("cap2.xhtml", it / 10.0))
        }
        assertNotNull(viewModel.reading().returnTo)

        viewModel.onPageChanged(page("cap2.xhtml", 0.9))
        assertNull(viewModel.reading().returnTo)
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

    private suspend fun openBook(uri: String = bookUri): ReaderViewModel {
        val finder = testBookFinder(RuntimeEnvironment.getApplication(), database)
        val opener = BookOpener(RuntimeEnvironment.getApplication())
        val viewModel = ReaderViewModel(uri, finder, opener, positions, voice)
        openedReaders += viewModel
        viewModel.reading()
        return viewModel
    }

    /** Espera a que el libro esté abierto y devuelve lo que muestra la pantalla. */
    private suspend fun ReaderViewModel.reading(): ReaderUiState.Reading =
        uiState.filterIsInstance<ReaderUiState.Reading>().first()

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
