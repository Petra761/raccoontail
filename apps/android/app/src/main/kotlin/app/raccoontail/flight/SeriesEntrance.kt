package app.raccoontail.flight

import androidx.compose.animation.AnimatedContentTransitionScope
import androidx.compose.animation.ContentTransform
import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseInOutCubic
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
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.RectangleShape
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.navigation.sheetEnters
import app.raccoontail.navigation.sheetLeaves
import kotlin.math.PI
import kotlin.math.hypot
import kotlin.math.pow
import kotlin.math.sin

private const val ENTER_MILLIS = 560
private const val LEAVE_MILLIS = 360

/** Cuándo llega el tomo a su sitio de la ficha, de 0 a 1. */
internal const val LANDED = 0.58f

/** Desde aquí la portada que se ve es la de la ficha, y no la que vuela. */
private const val SWAPPED = 0.6f

/** Cuánto se adelanta el tomo a medio camino. */
private val Lift = 16.dp

/** Frena al llegar. */
private val Settling = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)

/**
 * La entrada a la ficha de una serie: el tomo por el que se va se adelanta, el fondo se tiñe desde
 * él y los demás lomos se colocan a su lado. Al volver con la flecha, lo contrario.
 *
 * Uno para toda la app: sabe de dónde salió el tomo aunque la pantalla de antes ya no esté.
 *
 * @param places las portadas de la pantalla de antes.
 */
class SeriesEntrance(private val places: CoverPlaces) {
    /** En `false`, la ficha está quieta o se mueve como una hoja cualquiera. */
    internal var isFlying by mutableStateOf(false)
        private set

    private var isLeaving = false
    private var volumeId = -1L
    private var touch = Offset.Zero
    private var source: CoverPlace? = null

    /** Se guarda aparte: la pantalla de antes se quita mientras se lee la ficha. */
    private var sourceBounds: Rect? = null

    /** La portada de la ficha: hasta ahí vuela el tomo. */
    internal var landing: LayoutCoordinates? = null

    /** Antes de abrir la ficha. Sin [animates], aparece entera. */
    fun enter(volumeId: Long, animates: Boolean) {
        this.volumeId = volumeId
        touch = places.lastTouch.position
        isLeaving = false
        isFlying = animates
        if (animates) findSource()
    }

    /**
     * Antes de cerrarla con la flecha. Si su portada no se ve, se va como una hoja. Con la ficha
     * ya saliendo (doble toque) no hace nada: el tomo sigue hacia su sitio.
     */
    fun leave(volumeId: Long, animates: Boolean) {
        if (isLeaving) return
        this.volumeId = volumeId
        source = null
        sourceBounds = null
        isFlying = animates && landing?.isAttached == true
        isLeaving = isFlying
    }

    internal fun findSource() {
        source = places.find(volumeId, touch)?.also { it.isHidden = true }
        sourceBounds = source?.bounds
    }

    internal fun finish() {
        source?.isHidden = false
        source = null
        isFlying = false
        isLeaving = false
    }

    /** Dónde va el tomo, o `null` si la ficha todavía no se ha colocado. */
    internal fun coverRect(progress: Float, lift: Float): Rect? {
        val to = landingBounds() ?: return null
        // Si la portada no se ve en la pantalla de antes, llega desde arriba.
        val from = sourceBounds ?: to.translate(0f, -to.bottom - lift)
        return coverRect(from, to, progress, lift)
    }

    internal fun landingBounds(): Rect? = landing?.takeIf { it.isAttached }?.let {
        val size = it.size.toSize()
        Rect(it.positionInRoot(), size)
    }

    /** Cómo entra y sale la ficha, para `NavDisplay`. */
    val metadata: Map<String, Any> =
        NavDisplay.transitionSpec { if (isFlying) stay() else sheetEnters() } +
            NavDisplay.popTransitionSpec { if (isFlying) stay() else sheetLeaves() } +
            NavDisplay.predictivePopTransitionSpec { _ -> sheetLeaves() }

    /** Ninguna de las dos pantallas se mueve: todo lo dibuja la ficha. */
    private fun AnimatedContentTransitionScope<*>.stay(): ContentTransform =
        EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
}

/** Lo que va del [progress] entre dos momentos, de 0 a 1. */
internal fun part(progress: Float, from: Float, to: Float): Float =
    ((progress - from) / (to - from)).coerceIn(0f, 1f)

/** El tomo de camino: se adelanta [lift] y se ve algo mayor, como al sacarlo del estante. */
internal fun coverRect(from: Rect, to: Rect, progress: Float, lift: Float): Rect {
    val moved = EaseInOutCubic.transform(part(progress, 0f, LANDED))
    val raised = if (moved == 0f || moved == 1f) 0f else sin(PI * moved).toFloat()
    val rect = lerp(from, to, moved)
    val growth = rect.width * 0.03f * raised
    return Rect(
        left = rect.left - growth,
        top = rect.top - lift * raised,
        right = rect.right + growth,
        bottom = rect.bottom - lift * raised + rect.height * 0.06f * raised
    )
}

/** Por dónde va la entrada. En 1, la ficha está quieta. Se lee al dibujar. */
internal class EntranceProgress(
    val value: () -> Float,
    val landing: (LayoutCoordinates) -> Unit = {},
    val landingBounds: () -> Rect? = { null }
)

/** Fuera de `NavDisplay`, como en las pruebas, la ficha está siempre quieta. */
internal val LocalEntranceProgress =
    staticCompositionLocalOf { EntranceProgress(value = { 1f }) }

/**
 * La ficha mientras entra o sale. [cover] es el tomo que vuela, o `null` si aún no se sabe cuál es.
 */
@Composable
fun SeriesEntranceBox(
    entrance: SeriesEntrance,
    cover: (@Composable () -> Unit)?,
    content: @Composable () -> Unit
) {
    val transition = LocalNavAnimatedContentScope.current.transition
    val shown =
        transition.animateFloat(
            transitionSpec = {
                val isEntering = targetState == EnterExitState.Visible
                when {
                    !entrance.isFlying -> snap()
                    isEntering -> tween(ENTER_MILLIS, easing = LinearEasing)
                    else -> tween(LEAVE_MILLIS, easing = LinearEasing)
                }
            },
            label = "ficha"
        ) { if (it == EnterExitState.Visible) 1f else 0f }
    val progress =
        remember(entrance) {
            EntranceProgress(
                value = { if (entrance.isFlying) shown.value else 1f },
                landing = { entrance.landing = it },
                landingBounds = entrance::landingBounds
            )
        }
    val isLeaving = transition.targetState == EnterExitState.PostExit
    LaunchedEffect(isLeaving, entrance.isFlying) {
        if (isLeaving && entrance.isFlying) {
            // La pantalla de antes acaba de volver: en el cuadro siguiente ya está colocada.
            withFrameNanos {}
            entrance.findSource()
        }
    }
    val hasEntered = transition.currentState == EnterExitState.Visible && !isLeaving
    LaunchedEffect(hasEntered) { if (hasEntered) entrance.finish() }
    DisposableEffect(entrance) { onDispose { entrance.finish() } }

    CompositionLocalProvider(LocalEntranceProgress provides progress) {
        Box {
            Box(Modifier.tintedFromCover(entrance, progress.value)) { content() }
            if (entrance.isFlying && cover != null) {
                // Es una copia: no cuenta como una portada más de la pantalla.
                CompositionLocalProvider(LocalCoverPlaces provides null) {
                    Box(Modifier.flyingCover(entrance, progress.value)) { cover() }
                }
            }
        }
    }
}

/** La ficha se ve por un círculo que crece desde el tomo. */
private fun Modifier.tintedFromCover(entrance: SeriesEntrance, progress: () -> Float) =
    drawWithCache {
        val circle = Path()
        val farthest = hypot(size.width, size.height)
        onDrawWithContent {
            val grown = part(progress(), 0.04f, 0.66f)
            if (grown == 1f) {
                drawContent()
            } else {
                val center = entrance.coverRect(progress(), Lift.toPx())?.center ?: center
                circle.rewind()
                circle.addOval(
                    Rect(center, radius = farthest * EaseInOutCubic.transform(grown))
                )
                clipPath(circle) { this@onDrawWithContent.drawContent() }
            }
        }
    }

/** Tiene ya el tamaño con el que se posa: de camino solo se escala. */
private fun Modifier.flyingCover(entrance: SeriesEntrance, progress: () -> Float) = graphicsLayer {
    val rect = entrance.coverRect(progress(), Lift.toPx())
    if (rect == null || progress() > SWAPPED || size.width == 0f) {
        alpha = 0f
        return@graphicsLayer
    }
    transformOrigin = TransformOrigin(0f, 0f)
    translationX = rect.left
    translationY = rect.top
    scaleX = rect.width / size.width
    scaleY = rect.height / size.height
    val raised = sin(PI * part(progress(), 0f, LANDED)).toFloat()
    shadowElevation = 10.dp.toPx() * raised
    shape = RectangleShape
}

/** El tomo de la ficha: no se ve hasta que se posa el que vuela. */
@Composable
internal fun Modifier.landsHere(): Modifier {
    val entrance = LocalEntranceProgress.current
    return onPlaced(entrance.landing)
        .graphicsLayer { alpha = if (entrance.value() > SWAPPED) 1f else 0f }
}

/** Aparece cuando el tomo ya está en su sitio. Con [slides], subiendo un poco. */
@Composable
internal fun Modifier.appearsAfterCover(slides: Boolean = true): Modifier {
    val entrance = LocalEntranceProgress.current
    return graphicsLayer {
        val shown = part(entrance.value(), 0.55f, 1f)
        alpha = shown
        if (slides) translationY = 22.dp.toPx() * (1 - Settling.transform(shown))
    }
}

/** Un tomo que se coloca al lado del que voló, desde arriba. El más cercano llega antes. */
@Composable
internal fun Modifier.dropsBeside(distance: Int): Modifier {
    val entrance = LocalEntranceProgress.current
    return graphicsLayer {
        val start = 0.42f + 0.055f * (distance - 1)
        val dropped = part(entrance.value(), start, start + 0.26f)
        alpha = part(dropped, 0f, 0.4f)
        translationY = -46.dp.toPx() * (1 - overshoot(dropped))
    }
}

/** La faja se pone de izquierda a derecha cuando el tomo se posa. */
@Composable
internal fun Modifier.wrapsAfterCover(): Modifier {
    val entrance = LocalEntranceProgress.current
    return drawWithCache {
        onDrawWithContent {
            val wrapped = Settling.transform(part(entrance.value(), SWAPPED, 0.85f))
            if (wrapped == 1f) {
                drawContent()
            } else {
                clipRect(right = size.width * wrapped) { this@onDrawWithContent.drawContent() }
            }
        }
    }
}

/** La repisa crece desde debajo del tomo. */
@Composable
internal fun Modifier.growsUnderCover(): Modifier {
    val entrance = LocalEntranceProgress.current
    return graphicsLayer {
        val center = entrance.landingBounds()?.center?.x ?: 0f
        transformOrigin = TransformOrigin(center / size.width.coerceAtLeast(1f), 0f)
        scaleX = Settling.transform(part(entrance.value(), 0.3f, 0.6f))
    }
}

/** Se pasa un poco y vuelve, como algo que se deja caer. */
private fun overshoot(progress: Float): Float {
    val back = progress - 1
    return 1 + 2.4f * back.pow(3) + 1.4f * back * back
}
