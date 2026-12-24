package app.raccoontail.player

import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.series.BookLabel
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.BookFormat
import app.raccoontail.reader.VoiceControl
import app.raccoontail.reader.VoiceFailure
import app.raccoontail.reader.VoiceState
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val BOOK = "content://libro"
private val DAY_ONE = Instant.fromEpochSeconds(1)

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class MiniPlayerViewModelTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val voice = FakeVoiceControl()
    private val viewModel by lazy { MiniPlayerViewModel(voice, SeriesRepository(database)) }

    @Test
    fun `con la voz detenida no se muestra`() = playerTest {
        assertNull(viewModel.state.value)

        voice.state.value = VoiceState(bookUri = BOOK, playing = true)
        waitFor { it != null }

        voice.state.value = VoiceState()
        waitFor { it == null }
    }

    @Test
    fun `muestra que libro lee y que esta haciendo`() = playerTest {
        addBook("Un título")

        voice.state.value = VoiceState(bookUri = BOOK, loading = true, playing = true)
        val label = BookLabel("Un título", null)
        assertEquals(
            MiniPlayerState(BOOK, label, loading = true, playing = true),
            waitFor { it?.label != null }
        )

        voice.state.value = VoiceState(bookUri = BOOK, playing = false)
        assertEquals(
            MiniPlayerState(BOOK, label, loading = false, playing = false),
            waitFor { it?.loading == false }
        )
    }

    @Test
    fun `un libro que la app no conoce se puede pausar igual`() = playerTest {
        voice.state.value = VoiceState(bookUri = BOOK, playing = true)

        assertEquals(
            MiniPlayerState(BOOK, label = null, loading = false, playing = true),
            waitFor { it != null }
        )
    }

    private suspend fun addBook(title: String) = database.bookFileDao().insert(
        BookFileEntity(
            documentUri = BOOK,
            relativePath = "libro.epub",
            fileName = "libro.epub",
            format = BookFormat.EPUB,
            sizeBytes = 100,
            lastModifiedAt = DAY_ONE,
            embeddedTitle = title,
            addedAt = DAY_ONE
        )
    )

    private suspend fun waitFor(condition: (MiniPlayerState?) -> Boolean): MiniPlayerState? =
        withTimeout(5.seconds) { viewModel.state.first(condition) }

    /** Como en la app: el estado se observa mientras dura la prueba. */
    private fun playerTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            viewModel.state.launchIn(this)
            test()
        } finally {
            coroutineContext.cancelChildren()
            Dispatchers.resetMain()
            database.close()
        }
    }
}

private class FakeVoiceControl : VoiceControl {
    override val state = MutableStateFlow(VoiceState())
    override val failures = MutableSharedFlow<VoiceFailure>()

    override fun open(bookUri: String, from: Locator?) = Unit

    override fun playPause() = Unit

    override fun nextSpeed() = Unit

    override fun stop() = Unit

    override fun disconnect() = Unit
}
