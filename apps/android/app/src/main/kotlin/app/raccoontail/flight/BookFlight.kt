package app.raccoontail.flight

import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.navigation.sheetEnters
import app.raccoontail.navigation.sheetLeaves
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

private const val TO_CENTER_MILLIS = 300
private const val UNWRAP_MILLIS = 230
private const val GROW_MILLIS = 240
private const val OPEN_MILLIS = 340
private const val STAND_UP_MILLIS = 260
private const val LIE_DOWN_MILLIS = 220
private const val CLOSE_MILLIS = 190
private const val SHRINK_MILLIS = 230
private const val HIDE_LOGO_MILLIS = 180

/** Lo que se espera a la página con el libro cerrado. Pasado ese tiempo se enseña el logo. */
private val LATE_AFTER = 1.seconds

/** Lo mínimo que se ve el logo, para que no parpadee. */
private val LOGO_STAYS = 500.milliseconds

// Al mostrar la página el celular tiene trabajo atrasado y la tapa iría a saltos. Se espera a
// que haya unos cuantos cuadros seguidos a buen ritmo, pero sin pasarse.
private const val CALM_FRAMES = 4
private const val CALM_LIMIT_NANOS = 300_000_000L

/** Frena al llegar. */
private val Settling = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/** En qué momento está el libro que va o viene del lector. */
sealed interface BookFlight {
    /** `null` si no hay ninguno. */
    val book: BookInLibrary? get() = null

    data object None : BookFlight

    /** Sale de su sitio y crece hasta llenar la pantalla. */
    data class Opening(override val book: BookInLibrary) : BookFlight

    /** Llena la pantalla mientras el lector prepara la página, y se abre cuando está lista. */
    data class Waiting(override val book: BookInLibrary) : BookFlight

    /** Se cierra y vuelve a su sitio. */
    data class Closing(override val book: BookInLibrary) : BookFlight
}

/**
 * El libro que sale de su portada, crece y se abre sobre la página del lector, y que al volver
 * hace lo contrario. Lo dibuja [FlyingBook].
 *
 * @param scope el de una pantalla: las animaciones siguen su reloj.
 * @param hasAnimations en `false` se pasa de una pantalla a otra sin nada en medio.
 */
class BookFlightState(private val scope: CoroutineScope, private val hasAnimations: () -> Boolean) {
    var flight: BookFlight by mutableStateOf(BookFlight.None)
        private set

    /** De su sitio, en 0, al centro de la pantalla, en 1. Solo al empezar un libro. */
    internal val centered = Animatable(0f)

    /** Tumbado en el mini reproductor, en 0, o de pie, en 1. */
    internal val stood = Animatable(1f)

    /** De donde esté, en 0, a llenar la pantalla, en 1. */
    internal val grown = Animatable(0f)

    /** La faja que se quita al empezar un libro. */
    internal val unwrapped = Animatable(0f)

    /** La tapa. */
    internal val opened = Animatable(0f)

    /** La hoja con el logo que se ve si el lector tarda. */
    internal val waitingSheet = Animatable(0f)

    /** Debajo está el lector, y no la pantalla de la que sale el libro. */
    internal var isReaderBelow by mutableStateOf(false)
        private set

    internal var showsLogo by mutableStateOf(false)
        private set

    /** El sitio de la portada, o `null` si no se ve: entonces sale del centro. */
    internal var placeBounds: Rect? by mutableStateOf(null)
        private set

    /** El libro tumbado del que sale o al que vuelve, o `null` si no es ese. */
    internal var lyingBounds: Rect? by mutableStateOf(null)
        private set

    private var place: CoverPlace? = null
    private var isPageReady by mutableStateOf(false)
    private var job: Job? = null

    /** Dónde se tocó el libro que está abierto: al volver va a esa portada y no a otra igual. */
    private var openedFrom = Offset.Zero

    /**
     * Abre [book] desde su portada en [places]. Si ya hay otro libro en camino, lo deja y pasa
     * directamente al lector; si es el mismo (doble toque), no hace nada.
     *
     * @param lying el libro tumbado del mini reproductor, si es el que se tocó: se pone de pie
     *   antes de crecer.
     * @param showReader pone el lector. Se llama cuando el libro ya tapa la pantalla.
     */
    fun open(book: BookInLibrary, places: CoverPlaces, lying: CoverPlace?, showReader: () -> Unit) {
        val current = flight
        val isSameBook = current.book?.volume?.id == book.volume.id
        if (isSameBook && current !is BookFlight.Closing) return
        openedFrom = places.lastTouch.position
        if (current != BookFlight.None) {
            cancel()
            return showReader()
        }
        if (!hasAnimations()) return showReader()
        isPageReady = false
        flight = BookFlight.Opening(book)
        if (lying == null) leaveFrom(places.find(book.volume.id)) else leaveFromLying(lying)
        job =
            scope.launch {
                reset(isOpen = false)
                if (lying != null) {
                    stood.snapTo(0f)
                    stood.animateTo(1f, tween(STAND_UP_MILLIS, easing = LinearEasing))
                } else if (book.volume.status == ReadingStatus.PENDING) {
                    centered.animateTo(1f, tween(TO_CENTER_MILLIS, easing = Settling))
                    unwrapped.animateTo(1f, tween(UNWRAP_MILLIS))
                }
                grown.animateTo(1f, tween(GROW_MILLIS, easing = FastOutSlowInEasing))
                flight = BookFlight.Waiting(book)
                isReaderBelow = true
                showReader()
                if (withTimeoutOrNull(LATE_AFTER) { waitForPage() } == null) {
                    showLogoUntilReady()
                } else {
                    waitForCalm()
                    opened.animateTo(1f, tween(OPEN_MILLIS, easing = FastOutSlowInEasing))
                }
                land()
            }
    }

    /** La primera página ya se ve, o el libro no se pudo abrir. */
    fun onPageReady() {
        isPageReady = true
    }

    /**
     * Cierra [book] y lo devuelve a su portada.
     *
     * @param places las portadas de la pantalla de antes. Se piden cuando ya ha vuelto.
     * @param lying lo mismo con el libro tumbado del mini reproductor, si es este: la voz sigue.
     * @param hideReader quita el lector. Se llama cuando el libro ya lo tapa.
     */
    fun close(
        book: BookInLibrary,
        places: () -> CoverPlaces,
        lying: () -> CoverPlace?,
        hideReader: () -> Unit
    ) {
        if (flight != BookFlight.None) return
        if (!hasAnimations()) return hideReader()
        flight = BookFlight.Closing(book)
        isReaderBelow = true
        job =
            scope.launch {
                reset(isOpen = true)
                opened.animateTo(0f, tween(CLOSE_MILLIS, easing = FastOutSlowInEasing))
                isReaderBelow = false
                hideReader()
                // En dos cuadros la pantalla de antes ya está colocada.
                repeat(2) { withFrameNanos {} }
                waitForCalm()
                val spine = lying()
                if (spine == null) {
                    leaveFrom(places().find(book.volume.id, openedFrom))
                } else {
                    leaveFromLying(spine)
                }
                grown.animateTo(0f, tween(SHRINK_MILLIS, easing = FastOutSlowInEasing))
                if (spine != null) {
                    stood.animateTo(0f, tween(LIE_DOWN_MILLIS, easing = LinearEasing))
                }
                land()
            }
    }

    /** Se vuelve a pedir el libro que se está leyendo: si su lector se estaba cerrando, se queda. */
    fun keepReading() {
        if (flight is BookFlight.Closing && isReaderBelow) cancel()
    }

    /** Corta la animación. Devuelve `true` si el lector ya estaba debajo y hay que cerrarlo. */
    fun cancel(): Boolean {
        val wasReaderBelow = isReaderBelow
        job?.cancel()
        land()
        return wasReaderBelow
    }

    private suspend fun reset(isOpen: Boolean) {
        stood.snapTo(1f)
        centered.snapTo(0f)
        unwrapped.snapTo(0f)
        waitingSheet.snapTo(0f)
        grown.snapTo(if (isOpen) 1f else 0f)
        opened.snapTo(if (isOpen) 1f else 0f)
    }

    private fun leaveFrom(cover: CoverPlace?) {
        place = cover?.also { it.isHidden = true }
        placeBounds = cover?.bounds
    }

    private fun leaveFromLying(book: CoverPlace) {
        place = book.also { it.isHidden = true }
        lyingBounds = book.bounds
    }

    private fun land() {
        place?.isHidden = false
        place = null
        placeBounds = null
        lyingBounds = null
        showsLogo = false
        isReaderBelow = false
        flight = BookFlight.None
    }

    private suspend fun waitForPage() = snapshotFlow { isPageReady }.first { it }

    /** La tapa se abre sobre una hoja con el logo, que se quita cuando llega la página. */
    private suspend fun showLogoUntilReady() {
        waitingSheet.snapTo(1f)
        showsLogo = true
        opened.animateTo(1f, tween(OPEN_MILLIS, easing = FastOutSlowInEasing))
        delay(LOGO_STAYS)
        waitForPage()
        waitingSheet.animateTo(0f, tween(HIDE_LOGO_MILLIS))
    }

    /** Un cuadro va a buen ritmo si no tarda mucho más que el más rápido que se ha visto. */
    private suspend fun waitForCalm() {
        val start = withFrameNanos { it }
        var last = start
        var fastest = Long.MAX_VALUE
        var calm = 0
        while (calm < CALM_FRAMES && last - start < CALM_LIMIT_NANOS) {
            val now = withFrameNanos { it }
            val frame = now - last
            calm =
                when {
                    // El ritmo bueno era este: los de antes no contaban.
                    frame < fastest / 3 * 2 -> 1

                    frame < fastest / 2 * 3 -> calm + 1

                    else -> 0
                }
            fastest = minOf(fastest, frame)
            last = now
        }
    }
}

/** Con un libro en camino, el lector aparece y se va de golpe: lo tapa la portada. */
fun BookFlightState.readerTransitions(): Map<String, Any> {
    fun cut() = EnterTransition.None togetherWith ExitTransition.None

    fun isFlying() = flight != BookFlight.None
    return NavDisplay.transitionSpec { if (isFlying()) cut() else sheetEnters() } +
        NavDisplay.popTransitionSpec { if (isFlying()) cut() else sheetLeaves() } +
        NavDisplay.predictivePopTransitionSpec { _ -> sheetLeaves() }
}
