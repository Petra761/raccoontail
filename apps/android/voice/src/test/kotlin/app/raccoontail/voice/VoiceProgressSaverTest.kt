package app.raccoontail.voice

import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.reading.testReadingPositions
import app.raccoontail.domain.IgnoreReason
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TestTimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class VoiceProgressSaverTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val positions =
        testReadingPositions(RuntimeEnvironment.getApplication(), database = database)
    private val time = TestTimeSource()
    private val saver =
        VoiceProgressSaver(positions, ReadingStatusRepository(database, Clock.System), time)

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
    fun `no guarda nada de un libro quitado de la biblioteca`() = runBlocking {
        positions.savePosition("content://quitado", sentence(0.1))
        val fileId = checkNotNull(database.bookFileDao().byUri("content://quitado")).id
        database.readingProgressDao().delete(listOf(fileId))
        database
            .bookFileDao()
            .updateIgnored(fileId, IgnoreReason.REMOVED_FROM_LIBRARY, Clock.System.now())

        saver.save("content://quitado", sentence(0.2))

        assertNull(positions.position("content://quitado"))
    }

    @Test
    fun `la misma frase en otro libro se guarda`() = runBlocking {
        saver.save("content://uno", sentence(0.2))
        saver.save("content://otro", sentence(0.2))

        assertEquals(sentence(0.2), positions.position("content://otro"))
    }

    @Test
    fun `la voz suma tiempo solo mientras suena`() = runBlocking {
        saver.onSentence()
        time += 30.seconds
        saver.onPaused()
        time += 20.seconds
        saver.save("content://escuchado", sentence(0.2))

        assertEquals(30_000L, activeReading("content://escuchado"))
    }

    @Test
    fun `una frase muy larga tambien suma aunque no cambie la posicion`() = runBlocking {
        saver.save("content://escuchado", sentence(0.2))
        saver.onSentence()
        time += 30.seconds
        saver.onPaused()
        saver.save("content://escuchado", sentence(0.2))

        assertEquals(30_000L, activeReading("content://escuchado"))
    }

    private suspend fun activeReading(uri: String): Long? = database.bookFileDao().byUri(uri)?.let {
        database.readingProgressDao().byFile(it.id)?.activeReadingMs
    }

    private fun sentence(progression: Double) = Locator(
        href = Url("cap1.xhtml")!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(progression = progression)
    )
}
