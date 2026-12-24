package app.raccoontail.volume

import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.series.FileLocation
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private val DAY_ONE = Instant.fromEpochSeconds(1)

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
class VolumeActionsViewModelTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val repository = SeriesRepository(database)
    private val viewModel = VolumeActionsViewModel(repository, ReadingStatusRepository(database))

    @Test
    fun `tocar un tomo con varios archivos pregunta cual la primera vez`() = actionsTest {
        val series = addSeries(listOf("en", "es"))

        viewModel.open(series.volumes.first())

        val dialog = viewModel.dialog.value as VolumeDialog.ChooseFile
        assertEquals(listOf("en", "es"), dialog.files.map { it.language })
        assertEquals("es", dialog.suggested.language)
        assertNull(viewModel.bookToOpen.value)

        viewModel.read(dialog.suggested)

        assertEquals("content://1-es", viewModel.bookToOpen.value)
        assertNull(viewModel.dialog.value)
    }

    @Test
    fun `despues abre el ultimo leido`() = actionsTest {
        val volume = addSeries(listOf("en", "es")).volumes.first()
        val english = volume.files.first { it.language == "en" }
        database.seriesDao().updateLastReadFile(volume.id, english.fileId)
        val series = shelfSeries()

        viewModel.open(series.volumes.first())

        assertEquals("content://1-en", viewModel.bookToOpen.value)
        assertNull(viewModel.dialog.value)
    }

    @Test
    fun `tocar un tomo sin archivo explica que falta`() = actionsTest {
        val fileId = addSeries(listOf("es")).volumes.first().files.first().fileId
        database.bookFileDao().markMissing(fileId, DAY_ONE)
        val series = shelfSeries()

        viewModel.open(series.volumes.first())

        val dialog = viewModel.dialog.filterIsInstance<VolumeDialog.Missing>().soon()
        assertEquals(FileLocation("es.epub", null, "es.epub"), dialog.location)
        assertNull(viewModel.bookToOpen.value)
    }

    @Test
    fun `cambiar un estado se puede deshacer`() = actionsTest {
        val series = addSeries(listOf("es"))
        val volume = series.volumes.first()
        viewModel.showMenu(series, volume, fromShelf = true)

        viewModel.setStatus(series, volume, ReadingStatus.FINISHED)

        // El aviso queda detrás de la hoja: se cierra para que se vea.
        assertNull(viewModel.dialog.value)
        val message = viewModel.message.filterNotNull().soon()
        assertEquals(ReadingStatus.FINISHED, shelfSeries().volumes.first().status)

        viewModel.undo(message)

        withTimeout(5.seconds) {
            repository.shelf.first {
                it.single().volumes.first().status == ReadingStatus.PENDING
            }
        }
    }

    @Test
    fun `terminar la serie avisa de cuantos tomos cambiaron`() = actionsTest {
        val series = addSeries(listOf("es"), listOf("es"), listOf("es"))
        val volume = series.volumes.first()
        ReadingStatusRepository(database).setStatus(volume.id, ReadingStatus.FINISHED)

        viewModel.finishSeries(series.id)

        val message = viewModel.message.filterNotNull().soon()
        assertEquals(2, message.change.count)
    }

    /** Pone en el estante una serie. Cada lista son los idiomas de los archivos de un tomo. */
    private suspend fun addSeries(vararg volumes: List<String>): ShelfSeries {
        val seriesId =
            database.seriesDao().insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Serie",
                    createdAt = DAY_ONE
                )
            )
        volumes.forEachIndexed { index, languages ->
            val number = index + 1
            val volumeId =
                database.seriesDao().insert(
                    VolumeEntity(
                        seriesId = seriesId,
                        number = number.toDouble(),
                        createdAt = DAY_ONE
                    )
                )
            for (language in languages) {
                database.bookFileDao().insert(
                    BookFileEntity(
                        volumeId = volumeId,
                        documentUri = "content://$number-$language",
                        relativePath = "$language.epub",
                        fileName = "$language.epub",
                        format = BookFormat.EPUB,
                        sizeBytes = 100,
                        lastModifiedAt = DAY_ONE,
                        language = language,
                        addedAt = DAY_ONE
                    )
                )
            }
        }
        return shelfSeries()
    }

    private suspend fun shelfSeries(): ShelfSeries = repository.shelf.first().single()

    private suspend fun <T> Flow<T>.soon(): T = withTimeout(5.seconds) { first() }

    /** El ViewModel trabaja en el hilo principal: en las pruebas, el de la propia prueba. */
    private fun actionsTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            test()
        } finally {
            Dispatchers.resetMain()
            database.close()
        }
    }
}
