package app.raccoontail.data.series

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class RecentSearchesRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val storage by lazy {
        PreferenceDataStoreFactory.create { File(folder.root, "searches.preferences_pb") }
    }
    private val repository by lazy { RecentSearchesRepository(storage) }

    @Test
    fun `la ultima va primero y buscar lo mismo no la repite`() = runBlocking {
        for (search in listOf("makeine", "overlord", " Makeine ")) repository.add(search)

        assertEquals(listOf("Makeine", "overlord"), searches())
    }

    @Test
    fun `solo quedan las ocho ultimas`() = runBlocking {
        for (number in 1..10) repository.add("serie $number")

        assertEquals((10 downTo 3).map { "serie $it" }, searches())
    }

    @Test
    fun `se borran de una en una`() = runBlocking {
        for (search in listOf("a", "b", "c")) repository.add(search)

        repository.remove("b")

        assertEquals(listOf("c", "a"), searches())
    }

    @Test
    fun `una vacia no se guarda`() = runBlocking {
        repository.add("  ")

        assertEquals(emptyList<String>(), searches())
    }

    private suspend fun searches() = repository.searches.first()
}
