package app.raccoontail.data.reading

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.MutablePreferences
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import javax.inject.Inject
import javax.inject.Qualifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Letra del libro. [ORIGINAL] es la que trae. */
enum class ReaderFont { ORIGINAL, SERIF, SANS, LEGIBLE }

/** Color de la página. [VOLUME] sale de la portada del tomo. */
enum class PageBackground { LIGHT, DARK, TINTA, VOLUME }

/**
 * Cómo se ve el texto de los libros. Vale para todos.
 *
 * @property fontSize en porcentaje del tamaño del libro; uno de [FONT_SIZES].
 * @property lineHeight espacio entre renglones, uno de [LINE_HEIGHTS]. Con `null`, el del libro.
 * @property margins en porcentaje de los normales; uno de [MARGINS].
 * @property scroll el texto baja en cascada en vez de ir por páginas.
 */
data class ReaderSettings(
    val font: ReaderFont = ReaderFont.ORIGINAL,
    val fontSize: Int = 100,
    val lineHeight: Float? = null,
    val margins: Int = 100,
    val background: PageBackground = PageBackground.LIGHT,
    val scroll: Boolean = false
) {
    /** El texto no se ve como lo hizo la editorial. */
    val isTextChanged: Boolean get() = this != withOriginalText()

    fun withOriginalText() = ReaderSettings(background = background, scroll = scroll)

    companion object {
        val FONT_SIZES = (70..200 step 10).toList()
        val LINE_HEIGHTS = (12..20).map { it / 10f }
        val MARGINS = (50..200 step 25).toList()
    }
}

/** Recuerda cómo prefiere leer el usuario. */
class ReaderSettingsRepository @Inject constructor(
    @param:ReaderSettingsStorage private val dataStore: DataStore<Preferences>
) {
    val settings: Flow<ReaderSettings> =
        dataStore.data.map { it.toReaderSettings() }.distinctUntilChanged()

    suspend fun update(change: (ReaderSettings) -> ReaderSettings) {
        dataStore.edit { saved -> saved.put(change(saved.toReaderSettings())) }
    }

    /** Un valor que ya no se ofrece, de otra versión de la app, vale como si no estuviera. */
    private fun Preferences.toReaderSettings(): ReaderSettings {
        val default = ReaderSettings()
        return ReaderSettings(
            font = ReaderFont.entries.find { it.name == this[FONT] } ?: default.font,
            fontSize =
                this[FONT_SIZE]?.takeIf { it in ReaderSettings.FONT_SIZES } ?: default.fontSize,
            lineHeight = this[LINE_HEIGHT]?.takeIf { it in ReaderSettings.LINE_HEIGHTS },
            margins = this[MARGINS]?.takeIf { it in ReaderSettings.MARGINS } ?: default.margins,
            background =
                PageBackground.entries.find { it.name == this[BACKGROUND] } ?: default.background,
            scroll = this[SCROLL] ?: default.scroll
        )
    }

    private fun MutablePreferences.put(settings: ReaderSettings) {
        this[FONT] = settings.font.name
        this[FONT_SIZE] = settings.fontSize
        val lineHeight = settings.lineHeight
        if (lineHeight == null) remove(LINE_HEIGHT) else this[LINE_HEIGHT] = lineHeight
        this[MARGINS] = settings.margins
        this[BACKGROUND] = settings.background.name
        this[SCROLL] = settings.scroll
    }

    private companion object {
        val FONT = stringPreferencesKey("font")
        val FONT_SIZE = intPreferencesKey("font_size")
        val LINE_HEIGHT = floatPreferencesKey("line_height")
        val MARGINS = intPreferencesKey("margins")
        val BACKGROUND = stringPreferencesKey("background")
        val SCROLL = booleanPreferencesKey("scroll")
    }
}

/** Marca el almacenamiento de los ajustes del lector. */
@Qualifier
annotation class ReaderSettingsStorage
