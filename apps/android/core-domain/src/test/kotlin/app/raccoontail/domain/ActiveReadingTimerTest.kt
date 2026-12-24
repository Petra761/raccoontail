package app.raccoontail.domain

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import org.junit.Assert.assertEquals
import org.junit.Test

class ActiveReadingTimerTest {
    private val time = TestTimeSource()
    private val timer = ActiveReadingTimer(time)

    @Test
    fun `cuenta el tiempo entre una pagina y otra`() {
        timer.onTurned()
        time += 40.seconds
        timer.onTurned()

        assertEquals(40.seconds, timer.take())
    }

    @Test
    fun `el tiempo cuenta hasta un minuto despues de pasar pagina`() {
        timer.onTurned()
        time += 5.minutes
        timer.onTurned()

        assertEquals(1.minutes, timer.take())
    }

    @Test
    fun `al pausar se guarda lo leido y no se cuenta la pausa`() {
        timer.onTurned()
        time += 20.seconds
        timer.onPaused()
        time += 30.seconds
        timer.onTurned()
        time += 10.seconds
        timer.onTurned()

        assertEquals(30.seconds, timer.take())
    }

    @Test
    fun `lo que ya se tomo no se cuenta otra vez`() {
        timer.onTurned()
        time += 20.seconds
        timer.onTurned()
        timer.take()

        assertEquals(Duration.ZERO, timer.take())
    }
}
