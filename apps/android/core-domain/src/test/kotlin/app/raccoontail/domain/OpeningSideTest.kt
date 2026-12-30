package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Test

class OpeningSideTest {
    @Test
    fun `las novelas ligeras y el manga llevan el lomo a la derecha`() {
        assertEquals(OpeningSide.RIGHT_SPINE, openingSide(SeriesKind.LIGHT_NOVEL))
        assertEquals(OpeningSide.RIGHT_SPINE, openingSide(SeriesKind.MANGA))
    }

    @Test
    fun `los demas libros lo llevan a la izquierda`() {
        assertEquals(OpeningSide.LEFT_SPINE, openingSide(SeriesKind.OTHER))
    }
}
