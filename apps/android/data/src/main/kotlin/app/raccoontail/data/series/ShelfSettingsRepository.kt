package app.raccoontail.data.series

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.booleanPreferencesKey
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.raccoontail.domain.ShelfOrder
import javax.inject.Inject
import javax.inject.Qualifier
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Cómo se reparten las series en la pantalla principal. */
enum class ShelfView {
    BY_SERIES,
    GRID,

    /** Solo portadas, sin texto. */
    COVERS,
    LIST
}

/** @property showSpines en la vista por serie, los tomos leídos se ven de lomo. */
data class ShelfSettings(
    val view: ShelfView = ShelfView.BY_SERIES,
    val order: ShelfOrder = ShelfOrder.LAST_ACTIVITY,
    val showSpines: Boolean = true
)

/** Recuerda cómo prefiere ver el estante el usuario. */
class ShelfSettingsRepository @Inject constructor(
    @param:ShelfSettingsStorage private val dataStore: DataStore<Preferences>
) {
    val settings: Flow<ShelfSettings> =
        dataStore.data.map { saved ->
            val default = ShelfSettings()
            // Un nombre que ya no existe, de otra versión de la app, vale como si no estuviera.
            ShelfSettings(
                view = ShelfView.entries.find { it.name == saved[VIEW] } ?: default.view,
                order = ShelfOrder.entries.find { it.name == saved[ORDER] } ?: default.order,
                showSpines = saved[SHOW_SPINES] ?: default.showSpines
            )
        }

    suspend fun setView(view: ShelfView) {
        dataStore.edit { it[VIEW] = view.name }
    }

    suspend fun setOrder(order: ShelfOrder) {
        dataStore.edit { it[ORDER] = order.name }
    }

    suspend fun setShowSpines(show: Boolean) {
        dataStore.edit { it[SHOW_SPINES] = show }
    }

    private companion object {
        val VIEW = stringPreferencesKey("view")
        val ORDER = stringPreferencesKey("order")
        val SHOW_SPINES = booleanPreferencesKey("show_spines")
    }
}

/** Marca el almacenamiento de los ajustes del estante. */
@Qualifier
annotation class ShelfSettingsStorage
