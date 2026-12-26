package app.raccoontail.data.series

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.raccoontail.domain.ShelfOrder
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ShelfSettingsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val storage by lazy {
        PreferenceDataStoreFactory.create { File(folder.root, "shelf.preferences_pb") }
    }
    private val repository by lazy { ShelfSettingsRepository(storage) }

    @Test
    fun `al principio va por serie, por actividad y con lomos`() = runBlocking {
        assertEquals(
            ShelfSettings(ShelfView.BY_SERIES, ShelfOrder.LAST_ACTIVITY, showSpines = true),
            repository.settings.first()
        )
    }

    @Test
    fun `la vista, el orden y los lomos se recuerdan`() = runBlocking {
        repository.setView(ShelfView.COVERS)
        repository.setOrder(ShelfOrder.TITLE)
        repository.setShowSpines(false)

        assertEquals(
            ShelfSettings(ShelfView.COVERS, ShelfOrder.TITLE, showSpines = false),
            repository.settings.first()
        )
    }

    @Test
    fun `un ajuste desconocido vale como el de fabrica`() = runBlocking {
        storage.edit { it[stringPreferencesKey("view")] = "CAROUSEL" }

        assertEquals(ShelfView.BY_SERIES, repository.settings.first().view)
    }
}
