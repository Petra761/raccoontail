package app.raccoontail.reader

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

private const val MINIMUM = 48f
private const val WIDTH = 400f

class EndDetectorTest {
    private var rightToLeft = false
    private val detector = EndDetector(MINIMUM) { rightToLeft }

    @Test
    fun `solo cuenta desde la ultima pagina`() {
        assertFalse(detector.onTap(x = 390f, WIDTH))
        assertFalse(drag(x = -100f))

        detector.isAtEnd = true

        assertTrue(detector.onTap(x = 390f, WIDTH))
        assertTrue(drag(x = -100f))
    }

    @Test
    fun `el gesto que llega a la ultima pagina no la pasa`() {
        detector.onDragStart()
        detector.isAtEnd = true

        assertFalse(detector.onDragEnd(x = -100f, y = 0f))
    }

    @Test
    fun `retroceder o tocar el centro no es avanzar`() {
        detector.isAtEnd = true

        assertFalse(detector.onTap(x = 10f, WIDTH))
        assertFalse(detector.onTap(x = 200f, WIDTH))
        assertFalse(drag(x = 100f))
    }

    @Test
    fun `un arrastre corto o hacia arriba no es avanzar`() {
        detector.isAtEnd = true

        assertFalse(drag(x = -40f))
        assertFalse(drag(x = -60f, y = -200f))
    }

    @Test
    fun `de derecha a izquierda se avanza al reves`() {
        rightToLeft = true
        detector.isAtEnd = true

        assertTrue(detector.onTap(x = 10f, WIDTH))
        assertFalse(detector.onTap(x = 390f, WIDTH))
        assertTrue(drag(x = 100f))
        assertFalse(drag(x = -100f))
    }

    private fun drag(x: Float, y: Float = 0f): Boolean {
        detector.onDragStart()
        return detector.onDragEnd(x, y)
    }
}
