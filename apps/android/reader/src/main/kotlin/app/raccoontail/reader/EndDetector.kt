package app.raccoontail.reader

import kotlin.math.abs

/** Parte de la pantalla que, a cada lado, pasa página al tocarla. La misma que usa Readium. */
private const val EDGE = 0.3f

/**
 * Reconoce que se quiere seguir adelante estando ya en la última página. En cascada no hace
 * falta: lo sabe [ScrollListener], porque no queda ninguna parte a la que pasar.
 *
 * @param minimumDrag lo que hay que deslizar para que cuente, en píxeles.
 */
internal class EndDetector(
    private val minimumDrag: Float,
    private val isRightToLeft: () -> Boolean
) {
    /** Se ve la última página del libro. */
    var isAtEnd = false

    /** Lo estaba al apoyar el dedo: el gesto que llega a la última página no la pasa. */
    private var wasAtEnd = false

    fun onDragStart() {
        wasAtEnd = isAtEnd
    }

    /** El dedo se levantó habiéndose movido [x] a la derecha e [y] hacia abajo. */
    fun onDragEnd(x: Float, y: Float): Boolean {
        val forward = if (isRightToLeft()) x else -x
        return wasAtEnd && forward >= minimumDrag && forward > abs(y)
    }

    /** Se tocó a [x] del borde izquierdo de una pantalla de ancho [width]. */
    fun onTap(x: Float, width: Float): Boolean {
        val fromForwardEdge = if (isRightToLeft()) x else width - x
        return isAtEnd && fromForwardEdge < width * EDGE
    }
}
