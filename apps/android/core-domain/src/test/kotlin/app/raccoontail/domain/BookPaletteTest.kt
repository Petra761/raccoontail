package app.raccoontail.domain

import kotlin.math.abs
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class BookPaletteTest {
    @Test
    fun `todo se lee con cualquier color de portada`() {
        for (cover in coverColors()) {
            val spine = spineColor(listOf(CoverColor(cover, population = 10)))
            for (dark in listOf(false, true)) {
                val palette = bookPalette(spine, accent = null, dark = dark) ?: continue
                val name = "%06X oscuro=$dark".format(cover)
                with(palette) {
                    for (background in listOf(paper, paperStrong, sheet)) {
                        assertContrast(name, onPaper, background, 4.5)
                        assertContrast(name, onPaperSoft, background, 4.5)
                    }
                    assertContrast(name, onBackground, this.background, 4.5)
                    assertContrast(name, onBackgroundSoft, this.background, 4.5)
                    assertContrast(name, onMain, main, 4.5)
                    assertContrast(name, onPage, page, 4.5)
                    assertContrast(name, mark, paper, 3.0)
                }
            }
        }
    }

    @Test
    fun `una portada sin color deja los tonos de la app`() {
        for (spine in listOf(null, PAPER_SPINE, DARK_SPINE)) {
            assertNull(bookPalette(spine, accent = 0xFBDECA, dark = false))
        }
    }

    @Test
    fun `usa el segundo color de la portada, o una version clara del principal`() {
        assertEquals(0xFBDECA, bookPalette(0x90D4F2, 0xFBDECA, dark = false)?.accent)
        assertEquals(
            mix(0x7A1E2E, 0xFFFFFF, 0.45),
            bookPalette(0x7A1E2E, accent = null, dark = false)?.accent
        )
    }

    @Test
    fun `mezclar reparte cada color segun su parte`() {
        assertEquals(0xFF0000, mix(0xFF0000, 0x0000FF, 1.0))
        assertEquals(0x0000FF, mix(0xFF0000, 0x0000FF, 0.0))
        assertEquals(0x808080, mix(0xFFFFFF, 0x000000, 0.5))
    }

    @Test
    fun `un color que ya se lee no cambia`() {
        assertEquals(0x1D3A65, readableOn(0x1D3A65, 0xFFFFFF, atLeast = 4.5))
    }

    private fun assertContrast(name: String, color: Int, background: Int, atLeast: Double) {
        val contrast = contrast(color, background)
        assertTrue(
            "$name: %06X sobre %06X da %.2f".format(color, background, contrast),
            contrast >= atLeast
        )
    }

    /** 36 tonos, con 4 luminosidades y 2 saturaciones cada uno. */
    private fun coverColors(): List<Int> = (0 until 360 step 10).flatMap { hue ->
        listOf(0.25, 0.45, 0.65, 0.85).flatMap { lightness ->
            listOf(0.4, 0.9).map { saturation -> hsl(hue.toDouble(), saturation, lightness) }
        }
    }

    private fun hsl(hue: Double, saturation: Double, lightness: Double): Int {
        val chroma = (1 - abs(2 * lightness - 1)) * saturation
        fun channel(shift: Int): Int {
            val position = (shift + hue / 30) % 12
            val value = lightness - chroma / 2 * minOf(position - 3, 9 - position, 1.0)
                .coerceAtLeast(-1.0)
            return Math.round(value * 255).toInt()
        }
        return (channel(0) shl 16) or (channel(8) shl 8) or channel(4)
    }
}
