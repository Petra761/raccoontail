package app.raccoontail.reader

import android.animation.ValueAnimator
import androidx.lifecycle.lifecycleScope
import kotlin.math.abs
import kotlinx.coroutines.CoroutineStart
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.async
import kotlinx.coroutines.launch
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.input.DragEvent
import org.readium.r2.navigator.input.InputListener
import org.readium.r2.navigator.input.TapEvent
import org.readium.r2.navigator.preferences.ReadingProgression
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref

// La lectura en cascada. El libro es una lista de archivos y Readium desplaza cada uno, pero no
// pasa al siguiente al llegar al final: eso se hace aquí.

/** Parte de la pantalla que, a cada lado, avanza o retrocede al tocarla. */
private const val EDGE = 0.3f

/** Lo que se avanza con un toque: algo menos que la pantalla, para no perder el renglón. */
private const val STEP = 0.9

/** Cuánto hay que deslizar en el borde de una parte para cambiar de parte, en dp. */
private const val MINIMUM_DRAG = 56

private const val MEASURE =
    """
    (function() {
        var e = document.scrollingElement;
        return [Math.round(e.scrollTop), Math.round(window.innerHeight), e.scrollHeight].join(',');
    })()
    """

/** Por dónde va una parte del libro: lo que queda encima, lo que se ve y lo que mide. */
internal data class ScrollPosition(val top: Int, val height: Int, val total: Int) {
    // Los decimales de la pantalla dejan algún píxel sin recorrer.
    val isAtStart: Boolean get() = top <= SLACK
    val isAtEnd: Boolean get() = top + height >= total - SLACK

    /**
     * A qué parte se pasa si, estando aquí, se desliza el dedo [dragged] píxeles hacia abajo
     * (en negativo, hacia arriba): 1 a la siguiente, -1 a la anterior, 0 si no se cambia.
     */
    fun partsToMove(dragged: Float, minimum: Float): Int = when {
        dragged <= -minimum && isAtEnd -> 1
        dragged >= minimum && isAtStart -> -1
        else -> 0
    }

    private companion object {
        const val SLACK = 4
    }
}

/** Entiende lo que responde [MEASURE]: `"10,800,4000"`, con las comillas. */
internal fun scrollPositionFrom(answer: String?): ScrollPosition? {
    val numbers = answer?.trim('"')?.split(',')?.map { it.toIntOrNull() ?: return null }
    if (numbers?.size != 3) return null
    return ScrollPosition(numbers[0], numbers[1], numbers[2])
}

@OptIn(ExperimentalReadiumApi::class)
internal val EpubNavigatorFragment.isScrolling: Boolean get() = settings.value.scroll

@OptIn(ExperimentalReadiumApi::class)
internal suspend fun EpubNavigatorFragment.scrollPosition(): ScrollPosition? =
    scrollPositionFrom(evaluateJavascript(MEASURE))

/** En cascada, avanza al tocar los lados y cambia de parte al llegar a su borde. */
@OptIn(ExperimentalReadiumApi::class)
internal class ScrollListener(
    private val fragment: EpubNavigatorFragment,
    private val publication: Publication,
    private val onScrolled: () -> Unit,
    private val onPastEnd: () -> Unit
) : InputListener {
    /** Dónde estaba la parte al apoyar el dedo. */
    private var atDragStart: Deferred<ScrollPosition?>? = null

    override fun onTap(event: TapEvent): Boolean {
        if (!fragment.isScrolling) return false
        val side = event.point.x / fragment.publicationView.width
        val direction =
            when {
                side < EDGE -> -1
                side > 1 - EDGE -> 1
                else -> return false
            }
        val isRtl = fragment.settings.value.readingProgression == ReadingProgression.RTL
        scrollScreen(if (isRtl) -direction else direction)
        return true
    }

    override fun onDrag(event: DragEvent): Boolean {
        if (!fragment.isScrolling) return false
        when (event.type) {
            // Se mide ya: al soltar, la parte puede haber llegado al final con este gesto.
            DragEvent.Type.Start ->
                atDragStart =
                    fragment.lifecycleScope.async(start = CoroutineStart.UNDISPATCHED) {
                        fragment.scrollPosition()
                    }

            DragEvent.Type.Move -> Unit

            DragEvent.Type.End -> onDragEnd(dragged = event.offset.y)
        }
        return false
    }

    private fun onDragEnd(dragged: Float) {
        val minimum = MINIMUM_DRAG * fragment.resources.displayMetrics.density
        val measuring = atDragStart ?: return
        // Un toque también llega aquí, sin haberse movido.
        if (abs(dragged) >= minimum) onScrolled()
        fragment.lifecycleScope.launch {
            val parts = measuring.await()?.partsToMove(dragged, minimum) ?: 0
            if (parts != 0) goToPart(parts)
        }
    }

    private fun scrollScreen(direction: Int) {
        onScrolled()
        fragment.lifecycleScope.launch {
            val position = fragment.scrollPosition() ?: return@launch
            val isAtEdge = if (direction > 0) position.isAtEnd else position.isAtStart
            if (isAtEdge) {
                goToPart(direction)
            } else {
                // Falso con "Quitar animaciones" activado en el celular.
                val behavior = if (ValueAnimator.areAnimatorsEnabled()) "smooth" else "instant"
                fragment.evaluateJavascript(
                    "window.scrollBy({top: window.innerHeight * ${direction * STEP}, " +
                        "behavior: '$behavior'})"
                )
            }
        }
    }

    /**
     * Pasa al principio de la parte siguiente o, hacia atrás, al final de la anterior. Tras la
     * última se acaba el libro.
     */
    private fun goToPart(direction: Int) {
        val current = fragment.currentLocator.value.href
        val index = publication.readingOrder.indexOfFirstWithHref(current) ?: return
        if (index + direction > publication.readingOrder.lastIndex) return onPastEnd()
        val link = publication.readingOrder.getOrNull(index + direction) ?: return
        val start = publication.locatorFromLink(link) ?: return
        val progression = if (direction > 0) 0.0 else 1.0
        fragment.go(start.copyWithLocations(progression = progression), animated = false)
    }
}
