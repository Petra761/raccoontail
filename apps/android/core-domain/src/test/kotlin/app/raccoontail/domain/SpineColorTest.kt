package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SpineColorTest {
    @Test
    fun `gana el color vivo aunque el blanco ocupe mas`() {
        val cover = listOf(CoverColor(0xFFFFFF, 900), CoverColor(0x1D3A65, 100))

        assertEquals(0x1D3A65, spineColor(cover))
    }

    @Test
    fun `entre dos colores vivos gana el que ocupa mas`() {
        val cover = listOf(CoverColor(0x7A1E2E, 700), CoverColor(0x1E5A3A, 200))

        assertEquals(0x7A1E2E, spineColor(cover))
    }

    @Test
    fun `una portada en blanco y negro da un lomo crema`() {
        val cover = listOf(CoverColor(0xFFFFFF, 700), CoverColor(0x101010, 300))

        assertEquals(PAPER_SPINE, spineColor(cover))
        assertEquals(PAPER_SPINE, spineColor(emptyList()))
    }

    @Test
    fun `una portada casi negra da un lomo gris oscuro`() {
        val cover = listOf(CoverColor(0x0A0A0A, 900), CoverColor(0xFFFFFF, 100))

        assertEquals(DARK_SPINE, spineColor(cover))
    }

    @Test
    fun `el texto siempre se lee`() {
        val steps = listOf(0, 51, 102, 153, 204, 255)
        for (red in steps) {
            for (green in steps) {
                for (blue in steps) {
                    val color = (red shl 16) or (green shl 8) or blue
                    val spine = spineColor(listOf(CoverColor(color, population = 10)))
                    val contrast = contrast(spine, spineTextColor(spine))
                    assertTrue("%06X: %.2f".format(spine, contrast), contrast >= 4.5)
                }
            }
        }
    }

    @Test
    fun `el contraste es el de la norma de accesibilidad`() {
        assertEquals(21.0, contrast(0xFFFFFF, 0x000000), 0.01)
        assertEquals(1.0, contrast(0x3E5C8E, 0x3E5C8E), 0.01)
    }

    @Test
    fun `el texto va en tinta sobre claro y en blanco sobre oscuro`() {
        assertEquals(0x2B2F3E, spineTextColor(PAPER_SPINE))
        assertEquals(0xFFFFFF, spineTextColor(DARK_SPINE))
    }

    @Test
    fun `el segundo color es el mas presente entre los vivos de otro tono`() {
        val cover =
            listOf(
                CoverColor(0xFFFFFF, 900),
                CoverColor(0x90D4F2, 500),
                CoverColor(0x6FB8E0, 300),
                CoverColor(0xFBDECA, 200),
                CoverColor(0xD04040, 50)
            )

        assertEquals(0xFBDECA, accentColor(cover, spine = 0x90D4F2))
    }

    @Test
    fun `sin otro tono en la portada no hay segundo color`() {
        val blues = listOf(CoverColor(0x90D4F2, 500), CoverColor(0x4060D0, 300))
        val grays = listOf(CoverColor(0xFFFFFF, 500), CoverColor(0x808080, 300))

        assertNull(accentColor(blues, spine = 0x90D4F2))
        assertNull(accentColor(grays, spine = 0x90D4F2))
        assertNull(accentColor(emptyList(), spine = 0x90D4F2))
    }
}
