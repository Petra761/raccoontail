package app.raccoontail.main

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.layout.onPlaced
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.flight.part
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withTimeoutOrNull

/** Lo que tarda todo; cada libro sale un poco después que el anterior. */
private const val FAREWELL_MILLIS = 600
private const val BOOK_MILLIS = 440
private const val BOOK_GAP_MILLIS = 12

/** El aviso sale en cuanto se sabe cuántos libros hay. Si no llega, no se le espera más. */
private val NOTICE_WAIT = 1.seconds

private val Gathering = CubicBezierEasing(0.4f, 0.1f, 0.4f, 1f)

/**
 * El final de la primera revisión: los libros de la repisa se juntan en el aviso de "libros
 * nuevos para revisar".
 */
internal class ScanFarewell {
    /** Dónde están en la pantalla la repisa que se va y el aviso que llega. */
    var spots: Rect? = null
    var notice: Rect? by mutableStateOf(null)

    /** Cuántos libros había en la repisa. */
    var books = 0

    /** Se estaba revisando hasta hace un momento. */
    var isPending by mutableStateOf(false)

    val progress = Animatable(0f)
}

@Composable
internal fun rememberScanFarewell(content: MainContent): ScanFarewell {
    val farewell = remember { ScanFarewell() }
    SideEffect {
        if (content is MainContent.FirstScan) {
            farewell.isPending = true
            farewell.notice = null
        }
    }
    return farewell
}

/** Va encima del estante: lo destapa mientras los libros vuelan. */
@Composable
internal fun ScanFarewellOverlay(farewell: ScanFarewell, content: MainContent) {
    if (!farewell.isPending || content is MainContent.FirstScan) return
    val flies = content is MainContent.Library && farewell.books > 0 && systemAnimationsEnabled()
    LaunchedEffect(Unit) {
        if (flies) {
            farewell.progress.snapTo(0f)
            withTimeoutOrNull(NOTICE_WAIT) { snapshotFlow { farewell.notice }.first { it != null } }
            farewell.progress.animateTo(1f, tween(FAREWELL_MILLIS, easing = LinearEasing))
        }
        farewell.isPending = false
    }
    if (!flies) return
    val background = LocalBookColors.current.background
    var origin by remember { mutableStateOf(Offset.Zero) }
    Canvas(Modifier.fillMaxSize().onPlaced { origin = it.positionInRoot() }) {
        val now = farewell.progress.value * FAREWELL_MILLIS
        val notice = farewell.notice?.translate(-origin)
        val spots = farewell.spots?.translate(-origin) ?: return@Canvas
        // El aviso se descubre de izquierda a derecha y lo demás, a la vez.
        val veil = 1 - part(now, 200f, 520f)
        val top = notice?.bottom ?: 0f
        drawRect(background, Offset(0f, top), Size(size.width, size.height - top), alpha = veil)
        if (notice != null) {
            val shown = size.width * part(now, 120f, 500f)
            drawRect(background, Offset(shown, 0f), Size(size.width - shown, notice.bottom))
        }
        // La pila de libros del aviso o, si no hay aviso, se van donde están.
        val pile = notice?.let { Offset(it.left + 60.dp.toPx(), it.bottom - 31.dp.toPx()) }
        repeat(farewell.books) { index ->
            val from = spotRect(index, spots, density)
            if (pile == null) {
                drawSpine(from, spotColor(index), alpha = veil)
                return@repeat
            }
            val start = index * BOOK_GAP_MILLIS.toFloat()
            val moved = Gathering.transform(part(now, start, start + BOOK_MILLIS))
            if (moved == 1f) return@repeat
            val center =
                Offset(
                    x = lerp(from.center.x, pile.x, moved),
                    y = lerp(from.center.y, pile.y - (index % 3 - 1) * 12.dp.toPx(), moved)
                )
            val place = Rect(center - Offset(from.width / 2, from.height / 2), from.size)
            rotate(90 * moved, center) {
                drawSpine(place, spotColor(index), alpha = lerp(1f, 0.2f, moved))
            }
        }
    }
}
