package app.raccoontail.data.series

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.raccoontail.domain.titleKey
import javax.inject.Inject
import javax.inject.Qualifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

private const val MAX_SEARCHES = 8

/** Lo último que se buscó en la biblioteca, para no escribirlo otra vez. */
class RecentSearchesRepository @Inject constructor(
    @param:RecentSearchesStorage private val dataStore: DataStore<Preferences>
) {
    /** La más reciente va primero. */
    val searches: Flow<List<String>> = dataStore.data.map { it.searches() }

    /** Guarda [search]. Si ya estaba, pasa a ser la primera. */
    suspend fun add(search: String) {
        val text = search.trim()
        if (text.isEmpty()) return
        change { saved ->
            (listOf(text) + saved).distinctBy(::titleKey).take(MAX_SEARCHES)
        }
    }

    suspend fun remove(search: String) = change { it - search }

    private suspend fun change(update: (List<String>) -> List<String>) {
        dataStore.edit { it[SEARCHES] = update(it.searches()).joinToString("\n") }
    }

    private fun Preferences.searches(): List<String> =
        this[SEARCHES].orEmpty().lines().filter { it.isNotEmpty() }

    private companion object {
        /** Una por línea: el campo de búsqueda solo tiene una. */
        val SEARCHES = stringPreferencesKey("searches")
    }
}

/** Marca el almacenamiento de las búsquedas recientes. */
@Qualifier
annotation class RecentSearchesStorage
