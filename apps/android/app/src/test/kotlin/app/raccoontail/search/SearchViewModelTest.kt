package app.raccoontail.search

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.review.TestReview
import app.raccoontail.data.review.volume
import app.raccoontail.data.series.RecentSearchesRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.SeriesKind
import java.io.File
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class SearchViewModelTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val recent by lazy {
        RecentSearchesRepository(
            PreferenceDataStoreFactory.create { File(folder.root, "searches.preferences_pb") }
        )
    }
    private val viewModel by lazy {
        SearchViewModel(
            SeriesRepository(database),
            ReviewRepository(database, Clock.System),
            recent
        )
    }

    @Test
    fun `busca mientras se escribe, en el estante y en la revision`() = searchTest {
        addSeries("Overlord")
        TestReview(database, context).import("overlord 02.epub", volume("Overlord", 2.0))

        viewModel.search("over")
        val state = stateOf("over")

        assertEquals(listOf("Overlord"), state.results.series.map { it.series.title })
        assertEquals(1, state.results.pendingCount)

        viewModel.search("overx")
        assertEquals(true, stateOf("overx").results.isEmpty)
    }

    @Test
    fun `escribir no guarda la busqueda, abrir un resultado si`() = searchTest {
        viewModel.search("over")
        assertEquals(emptyList<String>(), stateOf("over").recent)

        viewModel.remember("over")
        val saved = withTimeout(5.seconds) {
            viewModel.uiState.filterNotNull().first { it.recent.isNotEmpty() }
        }
        assertEquals(listOf("over"), saved.recent)

        viewModel.forget("over")
        withTimeout(5.seconds) {
            viewModel.uiState.filterNotNull().first { it.recent.isEmpty() }
        }
    }

    private suspend fun stateOf(query: String) = withTimeout(5.seconds) {
        viewModel.uiState.filterNotNull().first { it.query == query }
    }

    private suspend fun addSeries(title: String) {
        val now = Instant.fromEpochSeconds(1)
        val series = database.seriesDao()
        val id =
            series.insert(
                SeriesEntity(kind = SeriesKind.LIGHT_NOVEL, primaryTitle = title, createdAt = now)
            )
        series.insert(VolumeEntity(seriesId = id, number = 1.0, createdAt = now))
    }

    private fun searchTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            test()
        } finally {
            Dispatchers.resetMain()
            database.close()
        }
    }
}
