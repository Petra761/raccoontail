package app.raccoontail.data.voice

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class VoiceSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val settings by lazy {
        VoiceSettingsRepository(
            PreferenceDataStoreFactory.create { File(folder.root, "voice.preferences_pb") }
        )
    }

    @Test
    fun `sin guardar nada la velocidad es normal y no hay libro`() = runBlocking {
        assertEquals(1f, settings.speed())
        assertNull(settings.bookUri())
    }

    @Test
    fun `recuerda la velocidad y el libro`() = runBlocking {
        settings.saveSpeed(1.5f)
        settings.saveBookUri("content://libro")

        assertEquals(1.5f, settings.speed())
        assertEquals("content://libro", settings.bookUri())
    }

    @Test
    fun `cada toque pasa a la velocidad siguiente y al final vuelve a la primera`() {
        val visited = generateSequence(0.75f, ::nextVoiceSpeed).take(6).toList()

        assertEquals(listOf(0.75f, 1f, 1.25f, 1.5f, 2f, 0.75f), visited)
    }
}
