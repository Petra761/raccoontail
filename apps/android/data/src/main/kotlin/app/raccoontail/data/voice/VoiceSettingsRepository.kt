package app.raccoontail.data.voice

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.first

/** Velocidades que ofrece la app, en el orden en que se recorren al tocar el botón. */
val VOICE_SPEEDS = listOf(0.75f, 1f, 1.25f, 1.5f, 2f)

/** Velocidad que sigue a [current]. Después de la última vuelve a la primera. */
fun nextVoiceSpeed(current: Float): Float =
    VOICE_SPEEDS.firstOrNull { it > current } ?: VOICE_SPEEDS.first()

/** Recuerda la velocidad de la voz y cuál fue el último libro que leyó. */
class VoiceSettingsRepository(private val dataStore: DataStore<Preferences>) {
    suspend fun speed(): Float = dataStore.data.first()[SPEED] ?: 1f

    suspend fun saveSpeed(speed: Float) {
        dataStore.edit { preferences -> preferences[SPEED] = speed }
    }

    /** Libro que lee la voz, para abrirlo al tocar la notificación. */
    suspend fun bookUri(): String? = dataStore.data.first()[BOOK_URI]

    suspend fun saveBookUri(bookUri: String) {
        dataStore.edit { preferences -> preferences[BOOK_URI] = bookUri }
    }

    companion object {
        private val SPEED = floatPreferencesKey("speed")
        private val BOOK_URI = stringPreferencesKey("book_uri")

        /** Repositorio con el almacenamiento real de la app. */
        fun create(context: Context) =
            VoiceSettingsRepository(context.applicationContext.voiceDataStore)
    }
}

// Fuera de la clase porque solo puede existir un DataStore por archivo.
private val Context.voiceDataStore by preferencesDataStore(name = "voice")
