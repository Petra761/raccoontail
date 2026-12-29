package app.raccoontail.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

/** En cascada, seguir deslizando en el borde de una parte lleva a la de al lado. */
class ScrollPositionTest {
    private val start = ScrollPosition(top = 0, height = 800, total = 4000)
    private val middle = ScrollPosition(top = 1500, height = 800, total = 4000)
    private val end = ScrollPosition(top = 3199, height = 800, total = 4000)

    @Test
    fun `al final, seguir hacia abajo pasa a la parte siguiente`() {
        assertEquals(1, end.partsToMove(dragged = -200f, minimum = 150f))
        assertEquals(0, middle.partsToMove(dragged = -200f, minimum = 150f))
        assertEquals(0, start.partsToMove(dragged = -200f, minimum = 150f))
    }

    @Test
    fun `al principio, seguir hacia arriba vuelve a la parte anterior`() {
        assertEquals(-1, start.partsToMove(dragged = 200f, minimum = 150f))
        assertEquals(0, middle.partsToMove(dragged = 200f, minimum = 150f))
        assertEquals(0, end.partsToMove(dragged = 200f, minimum = 150f))
    }

    @Test
    fun `una parte que cabe entera deja ir a los dos lados`() {
        val short = ScrollPosition(top = 0, height = 800, total = 800)

        assertEquals(1, short.partsToMove(dragged = -200f, minimum = 150f))
        assertEquals(-1, short.partsToMove(dragged = 200f, minimum = 150f))
    }

    @Test
    fun `un toque o un gesto corto no cambian de parte`() {
        assertEquals(0, end.partsToMove(dragged = 0f, minimum = 150f))
        assertEquals(0, end.partsToMove(dragged = -149f, minimum = 150f))
    }

    @Test
    fun `se entiende lo que responde la pagina`() {
        assertEquals(ScrollPosition(10, 800, 4000), scrollPositionFrom("\"10,800,4000\""))
        assertNull(scrollPositionFrom("null"))
        assertNull(scrollPositionFrom(null))
    }
}
