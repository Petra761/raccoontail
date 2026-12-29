package app.raccoontail.reader

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class PageHoldTest {
    private val narrow =
        PageMeasure(left = 20f, right = 20f, lines = listOf(20f, 40f), 10f, 20f)
    private val wide =
        PageMeasure(left = 40f, right = 30f, lines = listOf(30f, 60f, 90f), 14f, 30f)

    @Test
    fun `entiende lo que responde la pagina`() {
        val answer =
            """{"changes":3,"isReady":true,"index":25,"top":22.5,"page":{"left":20,
            "right":20,"lines":[20,40],"letterTop":10,"letterBottom":20}}"""

        assertEquals(HeldPage(3, true, 25, 22.5f, narrow), heldPageFrom(answer))
    }

    @Test
    fun `sin pagina, o sin nada sujeto, no hay medida`() {
        assertNull(heldPageFrom(null))
        assertNull(heldPageFrom("null"))
    }

    @Test
    fun `a medio camino, cada guia esta entre las dos medidas`() {
        val half = measureBetween(narrow, wide, 0.5f)

        assertEquals(30f, half.left)
        assertEquals(25f, half.right)
        assertEquals(12f, half.letterTop)
        // El tercer renglón no estaba: sale desde el último.
        assertEquals(listOf(25f, 50f, 65f), half.lines)
    }

    @Test
    fun `si la pagina empieza mas abajo, bajan los renglones y no los margenes`() {
        val lower = narrow.lowered(by = 30f)

        assertEquals(PageMeasure(20f, 20f, listOf(50f, 70f), 40f, 50f), lower)
    }

    @Test
    fun `al final del camino queda la medida nueva`() {
        assertEquals(wide, measureBetween(narrow, wide, 1f))
        assertEquals(narrow, measureBetween(wide, narrow, 1f))
    }
}
