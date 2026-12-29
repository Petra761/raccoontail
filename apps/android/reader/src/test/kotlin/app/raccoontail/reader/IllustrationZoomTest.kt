package app.raccoontail.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import org.junit.Assert.assertEquals
import org.junit.Test

/** Pantalla de 400 por 800. Una imagen de 200 por 200 la llena a lo ancho: se ve de 400. */
class IllustrationZoomTest {
    private val screen = Size(400f, 800f)
    private val center = Offset(200f, 400f)
    private val square = IllustrationZoom(screen, Size(200f, 200f), rotated = false)

    @Test
    fun `empieza entera y centrada`() {
        assertEquals(1f, square.scale)
        assertEquals(Offset.Zero, square.offset)
        assertRect(Rect(0f, 0f, 1f, 1f), square.visiblePart)
    }

    @Test
    fun `el zoom no baja de la imagen entera ni pasa de cinco veces`() {
        square.zoomBy(0.2f, center)
        assertEquals(1f, square.scale)

        square.zoomBy(100f, center)
        assertEquals(5f, square.scale)
    }

    @Test
    fun `lo que esta bajo los dedos no se mueve`() {
        // Al doble desde el centro del borde izquierdo: ese borde se queda donde está.
        square.zoomBy(2f, Offset(0f, 400f))

        assertRect(Rect(0f, 0f, 0.5f, 1f), square.visiblePart)
    }

    @Test
    fun `el doble toque acerca y vuelve a alejar`() {
        square.toggle(center)
        assertEquals(2.5f, square.scale)

        square.panBy(Offset(50f, 0f))
        square.toggle(center)
        assertEquals(1f, square.scale)
        assertEquals(Offset.Zero, square.offset)
    }

    @Test
    fun `no se sale de los bordes y devuelve lo que sobra`() {
        // Sin zoom no hay a dónde moverse.
        assertEquals(Offset(30f, 10f), square.panBy(Offset(30f, 10f)))

        // Al doble mide 800: sobran 200 por cada lado, y arriba y abajo cabe justa.
        square.zoomBy(2f, center)
        assertEquals(Offset(0f, 10f), square.panBy(Offset(150f, 10f)))
        assertEquals(Offset(100f, 0f), square.panBy(Offset(150f, 0f)))
        assertEquals(Offset(200f, 0f), square.offset)
        assertRect(Rect(0f, 0f, 0.5f, 1f), square.visiblePart)
    }

    @Test
    fun `una girada se mide como se ve`() {
        // 800 por 400 girada queda de 400 por 800: llena la pantalla.
        val wide = IllustrationZoom(screen, Size(800f, 400f), rotated = true)
        assertEquals(Size(400f, 800f), wide.fittedSize)

        wide.zoomBy(2f, center)
        assertRect(Rect(0.25f, 0.25f, 0.75f, 0.75f), wide.visiblePart)

        // Sin girar queda una franja de 400 por 200.
        val upright = IllustrationZoom(screen, Size(800f, 400f), rotated = false)
        assertEquals(Size(400f, 200f), upright.fittedSize)
        upright.zoomBy(2f, center)
        assertRect(Rect(0.25f, 0f, 0.75f, 1f), upright.visiblePart)
    }

    @Test
    fun `la miniatura lleva a cualquier parte sin quitar el zoom`() {
        val tall = IllustrationZoom(screen, Size(400f, 800f), rotated = false)
        tall.zoomBy(4f, center)

        tall.centerOn(Offset(0.5f, 0.25f))
        assertEquals(4f, tall.scale)
        assertRect(Rect(0.375f, 0.125f, 0.625f, 0.375f), tall.visiblePart)

        // En una esquina se queda en el borde.
        tall.centerOn(Offset(0f, 1f))
        assertRect(Rect(0f, 0.75f, 0.25f, 1f), tall.visiblePart)
    }

    private fun assertRect(expected: Rect, actual: Rect) {
        assertEquals(expected.left, actual.left, 0.001f)
        assertEquals(expected.top, actual.top, 0.001f)
        assertEquals(expected.right, actual.right, 0.001f)
        assertEquals(expected.bottom, actual.bottom, 0.001f)
    }
}
