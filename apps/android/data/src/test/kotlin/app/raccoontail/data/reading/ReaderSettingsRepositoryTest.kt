package app.raccoontail.data.reading

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReaderSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val storage by lazy {
        PreferenceDataStoreFactory.create { File(folder.root, "reader.preferences_pb") }
    }

    private fun repository() = ReaderSettingsRepository(storage)

    @Test
    fun `sin tocar nada el libro se ve como viene`() = runBlocking {
        val settings = repository().settings.first()

        assertEquals(ReaderSettings(), settings)
        assertFalse(settings.isTextChanged)
    }

    @Test
    fun `lo elegido sigue ahi al volver`() = runBlocking {
        val chosen =
            ReaderSettings(
                font = ReaderFont.LEGIBLE,
                fontSize = 130,
                lineHeight = 1.6f,
                margins = 75,
                background = PageBackground.VOLUME,
                scroll = true
            )

        repository().update { chosen }
        assertEquals(chosen, repository().settings.first())

        // Quitar el interlineado también se guarda.
        repository().update { it.copy(lineHeight = null) }
        assertEquals(chosen.copy(lineHeight = null), repository().settings.first())
    }

    @Test
    fun `un valor que ya no existe vale como el de siempre`() = runBlocking {
        storage.edit {
            it[stringPreferencesKey("font")] = "COMIC"
            it[stringPreferencesKey("background")] = "SEPIA"
            it[intPreferencesKey("font_size")] = 900
            it[intPreferencesKey("margins")] = 60
            it[floatPreferencesKey("line_height")] = 9f
        }

        assertEquals(ReaderSettings(), repository().settings.first())
    }

    @Test
    fun `restablecer el texto conserva el fondo y la cascada`() {
        val settings =
            ReaderSettings(
                font = ReaderFont.SANS,
                fontSize = 150,
                lineHeight = 2f,
                margins = 50,
                background = PageBackground.DARK,
                scroll = true
            )

        assertTrue(settings.isTextChanged)
        val original = settings.withOriginalText()
        assertEquals(ReaderSettings(background = PageBackground.DARK, scroll = true), original)
        assertFalse(original.isTextChanged)
    }
}
