package app.raccoontail.flight

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.snap
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Box
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.util.lerp
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.navigation.sheetEnters
import app.raccoontail.navigation.sheetLeaves

private const val FLY_MILLIS = 380
private const val TURN_MILLIS = 25

/** Los que van detrás del noveno vuelan a la vez que él. */
private const val MOST_TURNS = 8
private const val ENTER_MILLIS = FLY_MILLIS + TURN_MILLIS * MOST_TURNS
private const val LEAVE_MILLIS = 280

private val Flying = CubicBezierEasing(0.3f, 0.8f, 0.3f, 1f)
private val Returning = CubicBezierEasing(0.4f, 0f, 0.3f, 1f)

/**
 * Los libros que pasan de una pantalla a la siguiente, como los que salen de su caja y se reparten
 * en las repisas. Al volver con la flecha, lo contrario.
 *
 * @param places las portadas de la pantalla de antes, por su archivo.
 */
class BooksEntrance(private val places: CoverPlaces) {
    private enum class Mode { SHEET, FLIGHT, CUT }

    private var mode by mutableStateOf(Mode.SHEET)
    private var fileIds = emptyList<Long>()
    private var sources = emptyList<CoverPlace>()

    /** Se guardan aparte: la pantalla de antes se quita mientras se ve esta. */
    private var bounds by mutableStateOf(emptyMap<Long, Rect>())

    /** En `false`, la pantalla está quieta o se mueve como una hoja cualquiera. */
    internal val isFlying get() = mode == Mode.FLIGHT

    /** Antes de abrir la pantalla con los libros de [fileIds]. */
    fun enter(fileIds: List<Long>, animates: Boolean) {
        this.fileIds = fileIds
        findSources()
        mode = if (animates && sources.isNotEmpty()) Mode.FLIGHT else Mode.SHEET
        if (!isFlying) finish()
    }

    /** Antes de cerrarla con la flecha. */
    fun leave(animates: Boolean) {
        mode = if (animates) Mode.FLIGHT else Mode.SHEET
    }

    /** Antes de quitarla de golpe, porque ya no le queda ningún libro. */
    fun vanish() {
        mode = Mode.CUT
    }

    internal fun findSources() {
        val found = fileIds.mapNotNull { id -> places.find(id)?.let { id to it } }
        bounds = found.mapNotNull { (id, place) -> place.bounds?.let { id to it } }.toMap()
        sources = found.map { (_, place) -> place }
    }

    /** Con los de esta pantalla ya dibujados: si no, por un momento no se vería ninguno. */
    internal fun hideSources() {
        sources.forEach { it.isHidden = true }
    }

    internal fun finish() {
        sources.forEach { it.isHidden = false }
        sources = emptyList()
        mode = Mode.SHEET
    }

    internal fun boundsOf(fileId: Long): Rect? = bounds[fileId]

    /** Cómo entra y sale la pantalla, para `NavDisplay`. */
    val metadata: Map<String, Any> =
        NavDisplay.transitionSpec { if (isFlying) stay() else sheetEnters() } +
            NavDisplay.popTransitionSpec {
                when (mode) {
                    Mode.SHEET -> sheetLeaves()
                    Mode.FLIGHT -> stay()
                    Mode.CUT -> EnterTransition.None togetherWith ExitTransition.None
                }
            } +
            NavDisplay.predictivePopTransitionSpec { _ -> sheetLeaves() }

    /** Ninguna de las dos pantallas se mueve: solo los libros. */
    private fun AnimatedContentTransitionScope<*>.stay(): ContentTransform =
        EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
}

/** El vuelo de ahora mismo. Se lee al dibujar. */
internal class BooksFlight(
    /** Milisegundos desde que salieron de la caja. Al volver, van hacia atrás. */
    val elapsed: () -> Float,
    val isLeaving: () -> Boolean = { false },
    val boundsOf: (fileId: Long) -> Rect? = { null }
) {
    /** Por dónde va el libro que hace [index]: en 1 está en su sitio de esta pantalla. */
    fun book(index: Int): Float = if (isLeaving()) {
        1 - Returning.transform(1 - part(elapsed(), 0f, ENTER_MILLIS.toFloat()))
    } else {
        val start = TURN_MILLIS * index.coerceAtMost(MOST_TURNS).toFloat()
        Flying.transform(part(elapsed(), start, start + FLY_MILLIS))
    }

    /** Lo que se ve de lo demás. */
    fun rest(): Float = if (isLeaving()) {
        part(
            elapsed(),
            ENTER_MILLIS * 0.57f,
            ENTER_MILLIS.toFloat()
        )
    } else {
        part(elapsed(), 300f, 480f)
    }

    /** Lo que se ve del fondo y de la barra. */
    fun background(): Float =
        if (isLeaving()) part(elapsed(), 0f, ENTER_MILLIS.toFloat()) else part(elapsed(), 0f, 220f)
}

private val Still = BooksFlight(elapsed = { ENTER_MILLIS.toFloat() })

/** Fuera de `NavDisplay`, como en las pruebas, la pantalla está siempre quieta. */
internal val LocalBooksFlight = staticCompositionLocalOf { Still }

/** La pantalla a la que llegan los libros. Su fondo lo pone esta caja, con [background]. */
@Composable
fun BooksEntranceBox(entrance: BooksEntrance, background: Color, content: @Composable () -> Unit) {
    val transition = LocalNavAnimatedContentScope.current.transition
    val elapsed =
        transition.animateFloat(
            transitionSpec = {
                val isEntering = targetState == EnterExitState.Visible
                when {
                    !entrance.isFlying -> snap()
                    isEntering -> tween(ENTER_MILLIS, easing = LinearEasing)
                    else -> tween(LEAVE_MILLIS, easing = LinearEasing)
                }
            },
            label = "libros"
        ) { if (it == EnterExitState.Visible) ENTER_MILLIS.toFloat() else 0f }
    val isLeaving = transition.targetState == EnterExitState.PostExit
    val flight =
        remember(entrance, transition) {
            BooksFlight(
                elapsed = { if (entrance.isFlying) elapsed.value else ENTER_MILLIS.toFloat() },
                isLeaving = { transition.targetState == EnterExitState.PostExit },
                boundsOf = entrance::boundsOf
            )
        }
    LaunchedEffect(isLeaving, entrance.isFlying) {
        if (!entrance.isFlying) return@LaunchedEffect
        // Al volver, la pantalla de antes acaba de aparecer: en el cuadro siguiente ya está
        // colocada. Al entrar, en el siguiente ya se han dibujado los libros de esta.
        withFrameNanos {}
        if (isLeaving) entrance.findSources()
        entrance.hideSources()
    }
    val hasEntered = transition.currentState == EnterExitState.Visible && !isLeaving
    LaunchedEffect(hasEntered) { if (hasEntered) entrance.finish() }
    DisposableEffect(entrance) { onDispose { entrance.finish() } }

    CompositionLocalProvider(LocalBooksFlight provides flight) {
        Box(Modifier.drawBehind { drawRect(background, alpha = flight.background()) }) { content() }
    }
}

/** La portada de un archivo, que llega desde la pantalla de antes. */
@Composable
internal fun Modifier.fliesFromBefore(fileId: Long, index: Int): Modifier {
    val flight = LocalBooksFlight.current
    val place = remember { PlaceOnScreen() }
    return onPlaced { place.coordinates = it }.graphicsLayer {
        val progress = flight.book(index)
        val from = flight.boundsOf(fileId)
        if (progress == 1f || size.width == 0f) return@graphicsLayer
        val to = place.coordinates?.takeIf { it.isAttached }?.positionInRoot()
        if (from == null || to == null) {
            // Dentro de la caja no se veía.
            alpha = progress
            return@graphicsLayer
        }
        transformOrigin = TransformOrigin(0f, 0f)
        translationX = lerp(from.left - to.x, 0f, progress)
        translationY = lerp(from.top - to.y, 0f, progress)
        val scale = lerp(from.width / size.width, 1f, progress)
        scaleX = scale
        scaleY = scale
    }
}

private class PlaceOnScreen {
    var coordinates: LayoutCoordinates? = null
}

/** Aparece cuando los libros ya han llegado. */
@Composable
internal fun Modifier.appearsAfterBooks(): Modifier {
    val flight = LocalBooksFlight.current
    return graphicsLayer { alpha = flight.rest() }
}

/** Aparece mientras los libros están de camino, como el fondo. */
@Composable
internal fun Modifier.appearsWithBooks(): Modifier {
    val flight = LocalBooksFlight.current
    return graphicsLayer { alpha = flight.background() }
}
