package app.raccoontail.ending

import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val DAY_ONE = Instant.fromEpochSeconds(1)

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class EndOfVolumeViewModelTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())

    @Test
    fun `marcar como terminado cambia lo que dice la pantalla`() = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        val dao = database.seriesDao()
        val seriesId =
            dao.insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Serie",
                    createdAt = DAY_ONE
                )
            )
        val (first, second) =
            listOf(1.0, 2.0).map { number ->
                dao.insert(
                    VolumeEntity(seriesId = seriesId, number = number, createdAt = DAY_ONE)
                )
            }
        val viewModel =
            EndOfVolumeViewModel(
                first,
                SeriesRepository(database),
                ReadingStatusRepository(database, Clock.System)
            )

        withTimeout(5.seconds) {
            val opened = viewModel.uiState.filterNotNull().first()
            assertFalse(opened.isFinished)
            assertEquals(second, opened.next?.id)

            viewModel.markFinished()

            viewModel.uiState.first { it?.isFinished == true }
        }
        assertEquals(ReadingStatus.FINISHED, dao.volume(first)?.readingStatus)
        Dispatchers.resetMain()
        database.close()
    }
}
