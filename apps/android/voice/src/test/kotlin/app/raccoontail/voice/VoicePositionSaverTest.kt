package app.raccoontail.voice

import app.raccoontail.data.reading.testReadingPositions
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class VoicePositionSaverTest {
    private val positions = testReadingPositions(RuntimeEnvironment.getApplication())
    private val saver = VoicePositionSaver(positions)

    @Test
    fun `detener una voz pausada no la hace pasar por la lectura mas reciente`() = runBlocking {
        saver.save("content://escuchado", sentence(0.2))
        // Las fechas se guardan en milisegundos: sin la espera podrían coincidir.
        delay(5)
        positions.savePosition("content://leido-despues", sentence(0.1))
        delay(5)

        saver.save("content://escuchado", sentence(0.2))

        assertEquals("content://leido-despues", positions.lastBook.first()?.uri)
    }

    @Test
    fun `cada frase nueva se guarda`() = runBlocking {
        saver.save("content://escuchado", sentence(0.2))
        saver.save("content://escuchado", sentence(0.3))

        assertEquals(sentence(0.3), positions.position("content://escuchado"))
    }

    @Test
    fun `la misma frase en otro libro se guarda`() = runBlocking {
        saver.save("content://uno", sentence(0.2))
        saver.save("content://otro", sentence(0.2))

        assertEquals(sentence(0.2), positions.position("content://otro"))
    }

    private fun sentence(progression: Double) = Locator(
        href = Url("cap1.xhtml")!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(progression = progression)
    )
}
