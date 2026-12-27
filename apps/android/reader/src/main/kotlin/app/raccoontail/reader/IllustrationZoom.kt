package app.raccoontail.reader

import androidx.compose.animation.core.animate
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.util.lerp

private const val MAX_ZOOM = 5f
private const val DOUBLE_TAP_ZOOM = 2.5f

/**
 * Cuentas del zoom de una ilustración, sin dibujar nada. Las medidas van en píxeles y parten
 * de la imagen como se ve: si está girada, ya girada.
 *
 * @param container la pantalla.
 * @param image medidas de la imagen, sin girar.
 */
@Stable
internal class IllustrationZoom(private val container: Size, image: Size, rotated: Boolean) {
    /** Cuánto mide sin zoom, cuando se ve entera. */
    val fittedSize: Size =
        (if (rotated) Size(image.height, image.width) else image).let { seen ->
            seen * minOf(container.width / seen.width, container.height / seen.height)
        }

    /** De 1, la imagen entera, a 5. */
    var scale by mutableStateOf(1f)
        private set

    /** Cuánto se separa el centro de la imagen del centro de la pantalla. */
    var offset by mutableStateOf(Offset.Zero)
        private set

    /** Qué parte de la imagen se ve, de 0 a 1 en cada lado. */
    val visiblePart: Rect
        get() {
            val size = fittedSize * scale
            val left = container.center.x + offset.x - size.width / 2
            val top = container.center.y + offset.y - size.height / 2
            return Rect(
                left = (-left / size.width).coerceIn(0f, 1f),
                top = (-top / size.height).coerceIn(0f, 1f),
                right = ((container.width - left) / size.width).coerceIn(0f, 1f),
                bottom = ((container.height - top) / size.height).coerceIn(0f, 1f)
            )
        }

    /** Acerca o aleja sin mover el punto [around] de la pantalla. */
    fun zoomBy(factor: Float, around: Offset) {
        val newScale = (scale * factor).coerceIn(1f, MAX_ZOOM)
        val point = around - container.center
        val newOffset = point - (point - offset) * (newScale / scale)
        scale = newScale
        offset = newOffset.insideLimits()
    }

    /** Doble toque: acerca hacia [around] o, si ya había zoom, vuelve a verla entera. */
    fun toggle(around: Offset) =
        if (scale > 1f) zoomBy(1f / scale, around) else zoomBy(DOUBLE_TAP_ZOOM, around)

    /** Como [toggle], pero se ve cómo se acerca. */
    suspend fun animateToggle(around: Offset) {
        val fromScale = scale
        val fromOffset = offset
        toggle(around)
        val toScale = scale
        val toOffset = offset
        animate(0f, 1f) { part, _ ->
            scale = lerp(fromScale, toScale, part)
            offset = lerp(fromOffset, toOffset, part)
        }
    }

    /**
     * Mueve la imagen sin dejar hueco en los bordes. Devuelve lo que no se pudo mover: con
     * eso se pasa a la ilustración siguiente.
     */
    fun panBy(delta: Offset): Offset {
        val before = offset
        offset = (offset + delta).insideLimits()
        return delta - (offset - before)
    }

    /** Pone en el centro de la pantalla el punto [point] de la imagen, de 0 a 1. */
    fun centerOn(point: Offset) {
        val size = fittedSize * scale
        offset =
            Offset((0.5f - point.x) * size.width, (0.5f - point.y) * size.height).insideLimits()
    }

    private fun Offset.insideLimits(): Offset {
        val size = fittedSize * scale
        val maxX = ((size.width - container.width) / 2).coerceAtLeast(0f)
        val maxY = ((size.height - container.height) / 2).coerceAtLeast(0f)
        return Offset(x.coerceIn(-maxX, maxX), y.coerceIn(-maxY, maxY))
    }
}
