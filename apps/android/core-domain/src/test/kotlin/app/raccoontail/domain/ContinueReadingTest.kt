package app.raccoontail.domain

import app.raccoontail.domain.ReadingStatus.FINISHED
import app.raccoontail.domain.ReadingStatus.READING
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class ContinueReadingTest {
    @Test
    fun `aparece la serie con un tomo en lectura y el que le sigue`() {
        val series = series(volume(1.0, FINISHED), volume(2.0, READING), volume(3.0))

        val card = continueReading(listOf(series)).single()

        assertEquals(2.0, card.volume.number)
        assertEquals(3.0, card.next?.number)
    }

    @Test
    fun `con varios tomos en lectura aparece el leido mas recientemente`() {
        val series = series(volume(1.0, READING, readAt = 10), volume(5.0, READING, readAt = 20))

        assertEquals(5.0, continueReading(listOf(series)).single().volume.number)
    }

    @Test
    fun `al terminar un tomo aparece el siguiente`() {
        // El 1 se releyó después: aun así sigue el 3, tras el terminado más alto.
        val series =
            series(
                volume(1.0, FINISHED, readAt = 20),
                volume(2.0, FINISHED, readAt = 10),
                volume(3.0)
            )

        val card = continueReading(listOf(series)).single()

        assertEquals(3.0, card.volume.number)
        assertNull(card.next)
    }

    @Test
    fun `sin tomo siguiente la serie no aparece`() {
        assertEquals(
            emptyList<ContinueReading>(),
            continueReading(listOf(series(volume(1.0, FINISHED))))
        )
    }

    @Test
    fun `una serie sin empezar no aparece`() {
        assertEquals(emptyList<ContinueReading>(), continueReading(listOf(series(volume(1.0)))))
    }

    @Test
    fun `un libro suelto aparece mientras se lee`() {
        val reading = series(volume(null, READING), id = 1)
        val finished = series(volume(null, FINISHED), id = 2)

        assertEquals(listOf(1L), continueReading(listOf(reading, finished)).map { it.series.id })
    }

    @Test
    fun `lo leido mas recientemente va primero`() {
        val neverOpened = series(volume(1.0, READING), id = 1)
        val old = series(volume(1.0, READING, readAt = 10), id = 2)
        // Terminado hace poco: cuenta la lectura de la serie, no la del tomo que sigue.
        val recent = series(volume(1.0, FINISHED, readAt = 20), volume(2.0), id = 3)

        val cards = continueReading(listOf(neverOpened, old, recent))

        assertEquals(listOf(3L, 2L, 1L), cards.map { it.series.id })
    }
}
