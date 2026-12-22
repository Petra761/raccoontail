package app.raccoontail.domain

import app.raccoontail.domain.ReadingStatus.FINISHED
import app.raccoontail.domain.ReadingStatus.PENDING
import app.raccoontail.domain.ReadingStatus.READING
import org.junit.Assert.assertEquals
import org.junit.Test

class ReadingStatusTest {
    @Test
    fun `el estado automatico solo avanza`() {
        assertEquals(READING, PENDING.advancedTo(READING))
        assertEquals(FINISHED, READING.advancedTo(FINISHED))

        assertEquals(FINISHED, FINISHED.advancedTo(READING))
        assertEquals(READING, READING.advancedTo(PENDING))
    }
}
