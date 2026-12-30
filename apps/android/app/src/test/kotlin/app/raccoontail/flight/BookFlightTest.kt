package app.raccoontail.flight

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.shelf.previewShelf
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class BookFlightTest {
    @get:Rule
    val compose = createComposeRule()

    private val series = previewShelf().first()

    /** Uno que ya se está leyendo: se abre sin quitarle la faja. */
    private val book = BookInLibrary(series, series.currentVolume)
    private lateinit var flight: BookFlightState

    /** El libro tumbado del mini reproductor. */
    private val spine = CoverPlace(book.volume.id)

    /** Lo que pasó con la pantalla del lector, en orden. */
    private val screens = mutableListOf<String>()

    @Test
    fun `el lector aparece cuando el libro ya llena la pantalla`() {
        start()

        flight.open(book)
        frames(5)
        assertEquals(emptyList<String>(), screens)
        assertTrue(flight.flight is BookFlight.Opening)

        frames(15)
        assertEquals(listOf("lector"), screens)
        assertTrue(flight.flight is BookFlight.Waiting)
    }

    @Test
    fun `la tapa espera a la pagina`() {
        start()
        flight.open(book)

        // 600 ms: lo que suele tardar la página en el celular.
        frames(36)
        assertEquals(0f, flight.opened.value)

        flight.onPageReady()
        frames(35)
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `si la pagina ya esta lista se abre en seguida`() {
        start()
        flight.open(book) {
            screens += "lector"
            flight.onPageReady()
        }

        frames(50)

        assertEquals(BookFlight.None, flight.flight)
        assertFalse(flight.showsLogo)
    }

    @Test
    fun `si tarda demasiado se abre y enseña el logo`() {
        start()
        flight.open(book)

        frames(115)
        assertTrue(flight.showsLogo)
        assertEquals(1f, flight.opened.value)
        assertTrue(flight.flight is BookFlight.Waiting)

        // A los 3 segundos.
        frames(73)
        flight.onPageReady()
        frames(20)
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `dos toques seguidos abren un solo libro`() {
        start()

        flight.open(book)
        flight.open(book)
        frames(20)

        assertEquals(listOf("lector"), screens)
    }

    @Test
    fun `otro libro pedido durante la apertura se abre directamente`() {
        start()
        flight.open(book)
        frames(5)

        val other = BookInLibrary(series, series.volumes.first { it != series.currentVolume })
        flight.open(other) { screens += "otro lector" }
        frames(60)

        assertEquals(listOf("otro lector"), screens)
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `un libro pedido mientras se cierra el lector tambien se abre`() {
        start()
        flight.close(book, { CoverPlaces() }, { null }) { screens += "estante" }
        frames(28)
        assertEquals(listOf("estante"), screens)
        assertTrue(flight.flight is BookFlight.Closing)

        flight.open(book)

        assertEquals(listOf("estante", "lector"), screens)
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `si se pide el libro que se esta cerrando su lector se queda`() {
        start()
        flight.close(book, { CoverPlaces() }, { null }) { screens += "estante" }
        frames(5)

        flight.keepReading()
        frames(60)

        assertEquals(emptyList<String>(), screens)
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `atras corta la apertura en cualquier momento`() {
        start()

        flight.open(book)
        frames(5)
        assertFalse(flight.cancel())
        assertEquals(BookFlight.None, flight.flight)
        frames(30)
        assertEquals(emptyList<String>(), screens)

        flight.open(book)
        frames(20)
        // El lector ya estaba debajo: quien lo llama lo cierra.
        assertTrue(flight.cancel())
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `al volver se cierra la tapa antes de quitar el lector`() {
        start()

        flight.close(book, { CoverPlaces() }, { null }) { screens += "estante" }
        frames(6)
        assertEquals(emptyList<String>(), screens)

        frames(40)
        assertEquals(listOf("estante"), screens)
        assertEquals(BookFlight.None, flight.flight)
    }

    @Test
    fun `desde el mini reproductor se pone de pie antes de crecer`() {
        start()

        flight.open(book, CoverPlaces(), lying = spine) { screens += "lector" }
        frames(5)
        assertTrue(spine.isHidden)
        assertTrue(flight.stood.value in 0.01f..0.99f)
        assertEquals(0f, flight.grown.value)

        frames(35)
        assertEquals(1f, flight.stood.value)
        assertEquals(listOf("lector"), screens)
    }

    @Test
    fun `si la voz sigue vuelve al mini reproductor`() {
        start()

        flight.close(book, { CoverPlaces() }, { spine }) { screens += "estante" }
        frames(35)
        assertEquals(listOf("estante"), screens)
        assertTrue(spine.isHidden)

        frames(30)
        assertEquals(BookFlight.None, flight.flight)
        assertFalse(spine.isHidden)
    }

    @Test
    fun `sin animaciones se pasa directamente`() {
        start(hasAnimations = false)

        flight.open(book)
        assertEquals(listOf("lector"), screens)
        flight.close(book, { CoverPlaces() }, { null }) { screens += "estante" }

        assertEquals(listOf("lector", "estante"), screens)
        assertEquals(BookFlight.None, flight.flight)
    }

    private fun BookFlightState.open(
        book: BookInLibrary,
        showReader: () -> Unit = { screens += "lector" }
    ) = open(book, CoverPlaces(), lying = null, showReader)

    private fun start(hasAnimations: Boolean = true) {
        compose.setContent {
            val scope = rememberCoroutineScope()
            flight = BookFlightState(scope) { hasAnimations }
        }
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false
    }

    private fun frames(count: Int) = repeat(count) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }
}
