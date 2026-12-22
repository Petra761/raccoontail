package app.raccoontail.data.reading

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map

/** Último libro abierto, para ofrecer "Seguir leyendo". */
data class LastBook(val uri: String, val title: String)

/**
 * Recuerda en qué página quedó cada libro y cuál fue el último.
 *
 * Es provisional: guarda los datos en DataStore, pensado para datos pequeños. En
 * la sesión 4 pasan a la tabla `reading_progress` de la base de datos.
 */
class ReadingPositionRepository(private val dataStore: DataStore<Preferences>) {
    /** Se actualiza solo cada vez que se abre otro libro. */
    val lastBook: Flow<LastBook?> =
        dataStore.data.map { preferences ->
            val uri = preferences[LAST_BOOK_URI] ?: return@map null
            LastBook(uri = uri, title = preferences[LAST_BOOK_TITLE].orEmpty())
        }

    /** Posición guardada de [bookUri], o `null` si nunca se abrió. */
    suspend fun position(bookUri: String): String? = dataStore.data.first()[positionKey(bookUri)]

    /** Guarda la posición de [bookUri]: el texto JSON que produce Readium. */
    suspend fun savePosition(bookUri: String, locatorJson: String) {
        dataStore.edit { preferences -> preferences[positionKey(bookUri)] = locatorJson }
    }

    /**
     * Página en la que se estaba antes de saltar a otra parte de [bookUri], o `null`
     * si no hay ningún salto que deshacer.
     */
    suspend fun returnPosition(bookUri: String): String? =
        dataStore.data.first()[returnPositionKey(bookUri)]

    /** Guarda la página a la que volver. Con `null` la olvida. */
    suspend fun saveReturnPosition(bookUri: String, locatorJson: String?) {
        dataStore.edit { preferences ->
            if (locatorJson == null) {
                preferences.remove(returnPositionKey(bookUri))
            } else {
                preferences[returnPositionKey(bookUri)] = locatorJson
            }
        }
    }

    suspend fun saveLastBook(book: LastBook) {
        dataStore.edit { preferences ->
            preferences[LAST_BOOK_URI] = book.uri
            preferences[LAST_BOOK_TITLE] = book.title
        }
    }

    companion object {
        private val LAST_BOOK_URI = stringPreferencesKey("last_book_uri")
        private val LAST_BOOK_TITLE = stringPreferencesKey("last_book_title")

        private fun positionKey(bookUri: String) = stringPreferencesKey("position:$bookUri")

        private fun returnPositionKey(bookUri: String) =
            stringPreferencesKey("return_position:$bookUri")

        /** Repositorio con el almacenamiento real de la app. */
        fun create(context: Context) =
            ReadingPositionRepository(context.applicationContext.readingDataStore)
    }
}

// Fuera de la clase porque solo puede existir un DataStore por archivo: todos los
// repositorios que se creen comparten este.
private val Context.readingDataStore by preferencesDataStore(name = "reading")
