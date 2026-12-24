package app.raccoontail.data.series

import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.progressRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfVolume
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SeriesRepositoryTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val dao = database.seriesDao()
    private val repository = SeriesRepository(database)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `las series llegan con sus tomos y su ultima lectura`() = runBlocking {
        val readAt = Instant.fromEpochSeconds(50)
        val fileId = database.bookFileDao().insert(fileRow())
        database.readingProgressDao().save(progressRow(fileId, readAt))
        val seriesId = dao.insert(seriesRow("Serie A"))
        // El tomo 2 se guardó antes: llegan en orden de lectura, no de entrada.
        dao.insert(volumeRow(seriesId, 2.0))
        val volumeId =
            dao.insert(volumeRow(seriesId, 1.0, ReadingStatus.READING, lastReadFileId = fileId))
        database.bookFileDao().updateVolume(fileId, volumeId)

        val series = repository.shelf.first().single()

        assertEquals("Serie A", series.title)
        assertEquals(SeriesKind.LIGHT_NOVEL, series.kind)
        val (first, second) = series.volumes
        assertEquals(1.0, first.number)
        assertEquals(ReadingStatus.READING, first.status)
        assertEquals(readAt, first.lastReadAt)
        assertEquals(2.0, second.number)
        assertNull(second.lastReadAt)
    }

    @Test
    fun `el estado avanza solo`() = runBlocking {
        val volumeId = dao.insert(volumeRow(dao.insert(seriesRow()), 1.0))

        repository.advanceStatus(volumeId, ReadingStatus.READING)

        assertEquals(ReadingStatus.READING, savedVolume().status)
    }

    @Test
    fun `un tomo terminado a mano sigue terminado al avanzar solo`() = runBlocking {
        val volumeId = dao.insert(volumeRow(dao.insert(seriesRow()), 1.0))

        repository.setStatus(volumeId, ReadingStatus.FINISHED)
        repository.advanceStatus(volumeId, ReadingStatus.READING)

        assertEquals(ReadingStatus.FINISHED, savedVolume().status)
        assertEquals(true, dao.volume(volumeId)?.statusSetManually)
    }

    @Test
    fun `un tomo puesto en pendiente a mano vuelve a avanzar solo`() = runBlocking {
        val volumeId =
            dao.insert(volumeRow(dao.insert(seriesRow()), 1.0, ReadingStatus.FINISHED))

        repository.setStatus(volumeId, ReadingStatus.PENDING)
        repository.advanceStatus(volumeId, ReadingStatus.READING)

        assertEquals(ReadingStatus.READING, savedVolume().status)
        assertEquals(false, dao.volume(volumeId)?.statusSetManually)
    }

    private suspend fun savedVolume(): ShelfVolume =
        repository.shelf.first().single().volumes.single()
}
