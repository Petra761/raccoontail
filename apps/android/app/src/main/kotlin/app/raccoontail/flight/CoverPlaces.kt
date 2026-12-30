package app.raccoontail.flight

import androidx.compose.runtime.compositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.changedToDown
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.boundsInRoot
import androidx.compose.ui.layout.positionInRoot
import androidx.compose.ui.node.CompositionLocalConsumerModifierNode
import androidx.compose.ui.node.DrawModifierNode
import androidx.compose.ui.node.LayoutAwareModifierNode
import androidx.compose.ui.node.ModifierNodeElement
import androidx.compose.ui.node.ObserverModifierNode
import androidx.compose.ui.node.currentValueOf
import androidx.compose.ui.node.invalidateDraw
import androidx.compose.ui.node.observeReads
import androidx.compose.ui.unit.toSize
import kotlin.math.abs

/** Dónde se tocó la pantalla por última vez. */
class LastTouch {
    var position = Offset.Zero
        internal set
}

/** Anota los toques en [touch] sin quedárselos: los botones siguen recibiéndolos. */
fun Modifier.remembersTouches(touch: LastTouch): Modifier = pointerInput(touch) {
    awaitPointerEventScope {
        while (true) {
            val event = awaitPointerEvent(PointerEventPass.Initial)
            event.changes.firstOrNull { it.changedToDown() }?.let { touch.position = it.position }
        }
    }
}

/**
 * Dónde está cada portada de una pantalla, para que un libro pueda salir de su sitio y volver.
 *
 * Solo guarda a quién preguntar: la posición se calcula al pedirla, y así no trabaja mientras la
 * lista se desliza.
 */
class CoverPlaces(val lastTouch: LastTouch = LastTouch()) {
    private val places = mutableMapOf<Long, MutableList<CoverPlace>>()

    /**
     * La portada de un tomo, o `null` si no se ve. Un tomo puede estar dos veces, en "Continúa
     * leyendo" y en el estante: vale la que está más cerca de [near].
     */
    fun find(volumeId: Long, near: Offset = lastTouch.position): CoverPlace? = places[volumeId]
        ?.filter { it.isVisible }
        ?.minByOrNull { it.distanceTo(near) }

    internal fun add(volumeId: Long, place: CoverPlace) {
        places.getOrPut(volumeId) { mutableListOf() } += place
    }

    internal fun remove(volumeId: Long, place: CoverPlace) {
        val same = places[volumeId] ?: return
        same -= place
        if (same.isEmpty()) places -= volumeId
    }
}

/** Los sitios de la pantalla actual, o `null` si de ella no sale ningún libro. */
val LocalCoverPlaces = compositionLocalOf<CoverPlaces?> { null }

/** Anota que aquí está la portada de un tomo. Ver [CoverPlaces]. */
fun Modifier.coverPlace(volumeId: Long): Modifier = this then CoverPlaceElement(volumeId)

private data class CoverPlaceElement(val volumeId: Long) : ModifierNodeElement<CoverPlace>() {
    override fun create() = CoverPlace(volumeId)

    override fun update(node: CoverPlace) = node.changeVolume(volumeId)
}

/** El sitio de una portada. */
class CoverPlace internal constructor(private var volumeId: Long) :
    Modifier.Node(),
    LayoutAwareModifierNode,
    DrawModifierNode,
    CompositionLocalConsumerModifierNode,
    ObserverModifierNode {
    private var places: CoverPlaces? = null
    private var coordinates: LayoutCoordinates? = null

    /** El hueco que deja la portada mientras su libro vuela. */
    var isHidden = false
        set(value) {
            if (field == value) return
            field = value
            if (isAttached) invalidateDraw()
        }

    internal val isVisible: Boolean
        get() = attachedCoordinates()?.boundsInRoot()?.isEmpty == false

    /** Entera, aunque una parte quede fuera de la pantalla. `null` si ya no está. */
    val bounds: Rect?
        get() = attachedCoordinates()?.let {
            it.size.toSize().toRect().translate(it.positionInRoot())
        }

    /**
     * Cuánto hay hacia arriba o hacia abajo hasta [touch], en veces el alto de la portada. A los
     * lados no cuenta: en una lista se toca la fila entera.
     */
    internal fun distanceTo(touch: Offset): Float {
        val box = bounds ?: return Float.MAX_VALUE
        return abs(touch.y - touch.y.coerceIn(box.top, box.bottom)) / box.height
    }

    internal fun changeVolume(newId: Long) {
        if (newId == volumeId) return
        places?.remove(volumeId, this)
        volumeId = newId
        places?.add(volumeId, this)
    }

    override fun onAttach() = findPlaces()

    override fun onObservedReadsChanged() = findPlaces()

    private fun findPlaces() {
        places?.remove(volumeId, this)
        observeReads { places = currentValueOf(LocalCoverPlaces) }
        places?.add(volumeId, this)
    }

    override fun onDetach() {
        places?.remove(volumeId, this)
        places = null
        coordinates = null
        isHidden = false
    }

    override fun onPlaced(coordinates: LayoutCoordinates) {
        this.coordinates = coordinates
    }

    override fun ContentDrawScope.draw() {
        if (!isHidden) drawContent()
    }

    private fun attachedCoordinates() = coordinates?.takeIf { it.isAttached }
}
