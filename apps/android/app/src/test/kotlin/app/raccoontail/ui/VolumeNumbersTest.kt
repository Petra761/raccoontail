package app.raccoontail.ui

import app.raccoontail.domain.formatVolume
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class VolumeNumbersTest {
    private val mexico = Locale.forLanguageTag("es-MX")
    private val spain = Locale.forLanguageTag("es-ES")

    @Test
    fun `el tomo se escribe sin decimales de sobra y como en cada pais`() {
        assertEquals("4", formatVolume(4.0, mexico))
        assertEquals("4.5", formatVolume(4.5, mexico))
        assertEquals("4,5", formatVolume(4.5, spain))
        assertEquals("1200", formatVolume(1200.0, mexico))
    }

    @Test
    fun `los tomos seguidos se resumen a partir de tres`() {
        val numbers = listOf(1.0, 2.0, 4.0, 4.5, 7.0, 8.0, 9.0, 10.0)

        assertEquals(
            listOf(1.0..1.0, 2.0..2.0, 4.0..4.0, 4.5..4.5, 7.0..10.0),
            volumeRanges(numbers)
        )
        assertEquals(emptyList<ClosedRange<Double>>(), volumeRanges(emptyList()))
    }

    @Test
    fun `el tomo se puede escribir con punto o con coma`() {
        assertEquals(4.5, parseVolume("4.5"))
        assertEquals(4.5, parseVolume(" 4,5 "))
        assertEquals(12.0, parseVolume("12"))
        assertEquals(0.0, parseVolume("0"))
    }

    @Test
    fun `lo que no es un numero de tomo no se acepta`() {
        for (text in listOf("", "uno", "-1", "1.2.3", "NaN", "Infinity", "1e3", "4f", "99999")) {
            assertNull(text, parseVolume(text))
        }
    }

    @Test
    fun `los botones cambian el tomo de uno en uno`() {
        assertEquals("2", moveVolume("1", 1, mexico))
        assertEquals("0", moveVolume("1", -1, mexico))
        assertEquals("0", moveVolume("0", -1, mexico))
        assertEquals("5.5", moveVolume("4.5", 1, mexico))
        assertEquals("1", moveVolume("", 1, mexico))
    }
}
