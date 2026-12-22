package app.raccoontail.reader

import android.net.Uri
import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.reading.ReadingPositionRepository
import java.io.File
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class ReaderViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val voice = FakeVoiceControl()

    private val bookUri by lazy {
        Uri.fromFile(File(folder.root, "libro.epub").also(::writeTestEpub)).toString()
    }

    private val positions by lazy {
        ReadingPositionRepository(
            PreferenceDataStoreFactory.create { File(folder.root, "reading.preferences_pb") }
        )
    }

    @Before
    fun setUp() = Dispatchers.setMain(UnconfinedTestDispatcher())

    @After
    fun tearDown() = Dispatchers.resetMain()

    @Test
    fun `al saltar se puede volver a la pagina anterior`() = runBlocking {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))

        viewModel.onJump()
        viewModel.onPageChanged(page("notas.xhtml", 0.0))

        assertEquals(page("cap1.xhtml", 0.5), viewModel.reading().returnTo)
    }

    @Test
    fun `tras varios saltos seguidos se vuelve a la pagina de lectura`() = runBlocking {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()
        viewModel.onPageChanged(page("notas.xhtml", 0.0))

        viewModel.onJump()
        viewModel.onPageChanged(page("cap2.xhtml", 0.0))

        assertEquals(page("cap1.xhtml", 0.5), viewModel.reading().returnTo)
    }

    @Test
    fun `el boton de volver se quita al seguir leyendo en el sitio nuevo`() = runBlocking {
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
    fun `la pagina para volver sigue ahi al reabrir el libro`() = runBlocking {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))
        viewModel.onJump()
        // Se guarda en segundo plano: se espera a que termine.
        while (positions.returnPosition(bookUri) == null) delay(10)

        assertEquals(page("cap1.xhtml", 0.5), openBook().reading().returnTo)
    }

    @Test
    fun `tocar una nota la muestra sin moverse de la pagina`() = runBlocking {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.5))

        assertEquals(true, viewModel.showNote(Url("notas.xhtml#nt1")!!, footnote = null))

        assertEquals("[1] Nota del traductor.", viewModel.reading().note?.text)
        assertNull(viewModel.reading().returnTo)
        viewModel.onNoteClosed()
        assertNull(viewModel.reading().note)
    }

    @Test
    fun `mientras hay voz la pagina visible no se guarda y al apagarla si`() = runBlocking {
        val viewModel = openBook()
        positions.savePosition(bookUri, "posición de la voz")
        viewModel.voiceReads(page("cap1.xhtml", 0.2))
        viewModel.onBrowsed()
        viewModel.onPageChanged(page("cap2.xhtml", 0.5))
        assertEquals("posición de la voz", positions.position(bookUri))

        voice.state.value = VoiceState()

        while (positions.position(bookUri) == "posición de la voz") delay(10)
        assertEquals(page("cap2.xhtml", 0.5), positions.position(bookUri)?.toLocator())
    }

    @Test
    fun `al hojear las paginas dejan de seguir a la voz hasta volver a ella`() = runBlocking {
        val viewModel = openBook()
        viewModel.voiceReads(page("cap1.xhtml", 0.2))
        assertEquals(true, viewModel.reading().followingVoice)

        viewModel.onBrowsed()
        assertEquals(false, viewModel.reading().followingVoice)

        viewModel.onGoToVoice()
        assertEquals(true, viewModel.reading().followingVoice)
    }

    @Test
    fun `saltar con la voz sonando no la mueve ni ofrece el otro boton de volver`() = runBlocking {
        val viewModel = openBook()
        viewModel.onPageChanged(page("cap1.xhtml", 0.2))
        viewModel.voiceReads(page("cap1.xhtml", 0.2))

        viewModel.onJump()

        assertEquals(false, viewModel.reading().followingVoice)
        assertNull(viewModel.reading().returnTo)
        assertEquals(emptyList<Locator?>(), voice.openedFrom)
    }

    @Test
    fun `la voz de otro libro no aparece en este`() = runBlocking {
        val viewModel = openBook()

        voice.reads("content://otro", page("cap1.xhtml", 0.2))

        assertNull(viewModel.reading().voice)
    }

    @Test
    fun `leer desde aqui lleva la voz a la pagina y vuelve a seguirla`() = runBlocking {
        val viewModel = openBook()
        viewModel.voiceReads(page("cap1.xhtml", 0.2))
        viewModel.onBrowsed()

        viewModel.onListen(from = page("cap2.xhtml", 0.5))

        assertEquals(listOf(page("cap2.xhtml", 0.5)), voice.openedFrom)
        assertEquals(true, viewModel.reading().followingVoice)
    }

    /** Pone la voz en [sentence] y espera a que el lector se entere. */
    private suspend fun ReaderViewModel.voiceReads(sentence: Locator) {
        voice.reads(bookUri, sentence)
        uiState.first { (it as? ReaderUiState.Reading)?.voice != null }
    }

    private suspend fun openBook(): ReaderViewModel {
        val opener = BookOpener(RuntimeEnvironment.getApplication())
        return ReaderViewModel(bookUri, opener, positions, voice).also { it.reading() }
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
