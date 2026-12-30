package app.raccoontail.data.reading

import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ReadingStatus.FINISHED
import app.raccoontail.domain.ReadingStatus.PENDING
import app.raccoontail.domain.ReadingStatus.READING
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class ReadingStatusRepositoryTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val dao = database.seriesDao()
    private val progress = database.readingProgressDao()
    private val statuses = ReadingStatusRepository(database, Clock.System)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `a los dos minutos el tomo pasa a leyendo`() = runBlocking {
        val volumes = seriesWith(PENDING)

        statuses.addActiveReading(uri(1), 110.seconds)
        assertEquals(PENDING, volumes.status(1))

        statuses.addActiveReading(uri(1), 10.seconds)
        assertEquals(READING, volumes.status(1))
        assertEquals(false, dao.volume(volumes[0])?.statusSetManually)
    }

    @Test
    fun `los dos minutos se pueden repartir entre dos archivos del tomo`() = runBlocking {
        val volumes = seriesWith(PENDING)
        addFile("content://otro-idioma", volumes[0])

        statuses.addActiveReading(uri(1), 1.minutes)
        statuses.addActiveReading("content://otro-idioma", 1.minutes)

        assertEquals(READING, volumes.status(1))
    }

    @Test
    fun `un archivo que no esta en el estante suma su tiempo`() = runBlocking {
        val fileId = addFile("content://suelto", volumeId = null)

        statuses.addActiveReading("content://suelto", 30.seconds)

        assertEquals(30_000L, progress.byFile(fileId)?.activeReadingMs)
    }

    @Test
    fun `hojear hasta el final no termina un tomo pendiente`() = runBlocking {
        val volumes = seriesWith(PENDING)

        statuses.finishReading(uri(1))

        assertEquals(PENDING, volumes.status(1))
    }

    @Test
    fun `un tomo en lectura se termina en la ultima pagina`() = runBlocking {
        val volumes = seriesWith(READING)

        statuses.finishReading(uri(1))

        assertEquals(FINISHED, volumes.status(1))
    }

    @Test
    fun `leer dos minutos el siguiente termina el anterior`() = runBlocking {
        val volumes = seriesWith(FINISHED, READING, PENDING)
        saveProgress(2, 0.97)

        statuses.addActiveReading(uri(3), 1.minutes)
        assertEquals(READING, volumes.status(2))

        statuses.addActiveReading(uri(3), 1.minutes)
        assertEquals(listOf(FINISHED, FINISHED, READING), volumes.statuses())
    }

    @Test
    fun `el anterior tambien se termina si el siguiente ya estaba en lectura`() = runBlocking {
        val volumes = seriesWith(READING, READING)
        saveProgress(1, 0.5)
        statuses.addActiveReading(uri(2), 2.minutes)
        assertEquals(READING, volumes.status(1))

        saveProgress(1, 0.95)
        statuses.addActiveReading(uri(2), 5.seconds)

        assertEquals(FINISHED, volumes.status(1))
    }

    @Test
    fun `si el usuario puso el anterior en lectura, leer el siguiente no lo termina`() =
        runBlocking {
            val volumes = seriesWith(FINISHED, READING)
            saveProgress(1, 0.97)
            statuses.setStatus(volumes[0], READING)

            statuses.addActiveReading(uri(2), 2.minutes)
            assertEquals(READING, volumes.status(1))

            // Su última página sí lo termina.
            statuses.finishReading(uri(1))
            assertEquals(FINISHED, volumes.status(1))
        }

    @Test
    fun `un anterior a medias sigue en lectura`() = runBlocking {
        val volumes = seriesWith(FINISHED, READING, PENDING)
        saveProgress(2, 0.6)

        statuses.addActiveReading(uri(3), 2.minutes)

        assertEquals(listOf(FINISHED, READING, READING), volumes.statuses())
    }

    @Test
    fun `leer un tomo mas adelantado no toca los que no son el anterior`() = runBlocking {
        val volumes = seriesWith(FINISHED, READING, PENDING, PENDING)
        saveProgress(2, 0.97)

        statuses.addActiveReading(uri(4), 2.minutes)

        assertEquals(listOf(FINISHED, READING, PENDING, READING), volumes.statuses())
    }

    @Test
    fun `volver a pendiente empieza la cuenta de cero`() = runBlocking {
        val volumes = seriesWith(PENDING)
        statuses.addActiveReading(uri(1), 2.minutes)

        statuses.setStatus(volumes[0], PENDING)
        assertEquals(true, dao.volume(volumes[0])?.statusSetManually)
        statuses.addActiveReading(uri(1), 1.minutes)
        assertEquals(PENDING, volumes.status(1))

        statuses.addActiveReading(uri(1), 1.minutes)
        assertEquals(READING, volumes.status(1))
    }

    @Test
    fun `un tomo terminado sigue terminado al releerlo`() = runBlocking {
        val volumes = seriesWith(PENDING)
        statuses.setStatus(volumes[0], FINISHED)

        statuses.addActiveReading(uri(1), 10.minutes)

        assertEquals(FINISHED, volumes.status(1))
    }

    @Test
    fun `marcar hasta un tomo termina ese y los anteriores`() = runBlocking {
        val volumes = seriesWith(FINISHED, READING, PENDING, PENDING)

        val change = statuses.finishUpTo(volumes[2])

        assertEquals(listOf(FINISHED, FINISHED, FINISHED, PENDING), volumes.statuses())
        // El primero ya estaba terminado: no cuenta como cambio.
        assertEquals(2, change.count)
    }

    @Test
    fun `marcar la serie termina todos sus tomos, tambien los que no tienen numero`() =
        runBlocking {
            val volumes = seriesWith(READING, PENDING)
            val extra = dao.insert(volumeRow(checkNotNull(dao.volume(volumes[0])).seriesId, null))

            statuses.finishSeries(checkNotNull(dao.volume(volumes[0])).seriesId)

            assertEquals(listOf(FINISHED, FINISHED), volumes.statuses())
            assertEquals(FINISHED, dao.volume(extra)?.readingStatus)
        }

    @Test
    fun `deshacer devuelve los estados y conserva la pagina`() = runBlocking {
        val volumes = seriesWith(FINISHED, READING, PENDING)
        val change = statuses.finishUpTo(volumes[2])
        // Mientras el aviso sigue a la vista se avanza en el tomo 2.
        saveProgress(2, 0.7)

        statuses.undo(change)

        assertEquals(listOf(FINISHED, READING, PENDING), volumes.statuses())
        assertEquals(0.7, progress.byFile(fileOf(2))?.progression)
    }

    @Test
    fun `deshacer un paso a pendiente recupera el tiempo leido`() = runBlocking {
        val volumes = seriesWith(PENDING)
        statuses.addActiveReading(uri(1), 2.minutes)

        statuses.undo(statuses.setStatus(volumes[0], PENDING))

        assertEquals(READING, volumes.status(1))
        assertEquals(120_000L, progress.byFile(fileOf(1))?.activeReadingMs)
    }

    @Test
    fun `se guarda cuando cambio el estado y deshacer devuelve la fecha`() = runBlocking {
        val volumes = seriesWith(PENDING)
        val before = Clock.System.now()

        val change = statuses.setStatus(volumes[0], FINISHED)

        // Se guarda en milisegundos.
        val changedAt = checkNotNull(dao.volume(volumes[0])?.statusChangedAt)
        assertTrue(changedAt >= before - 1.seconds)
        statuses.undo(change)
        assertEquals(null, dao.volume(volumes[0])?.statusChangedAt)
    }

    @Test
    fun `elegir el estado que ya tiene no cambia nada`() = runBlocking {
        val volumes = seriesWith(READING)

        assertTrue(statuses.setStatus(volumes[0], READING).isEmpty)
        assertFalse(statuses.setStatus(volumes[0], FINISHED).isEmpty)
    }

    /** Una serie con un tomo por estado, numerados desde 1, y un archivo por tomo. */
    private suspend fun seriesWith(vararg statuses: ReadingStatus): List<Long> {
        val seriesId = dao.insert(seriesRow())
        return statuses.mapIndexed { index, status ->
            val volumeId = dao.insert(volumeRow(seriesId, index + 1.0, status))
            dao.updateLastReadFile(volumeId, addFile(uri(index + 1), volumeId))
            volumeId
        }
    }

    private fun uri(number: Int) = "content://tomo-$number"

    private suspend fun fileOf(number: Int): Long =
        checkNotNull(database.bookFileDao().byUri(uri(number))).id

    /** Un archivo que ya se abrió: tiene posición guardada. */
    private suspend fun addFile(uri: String, volumeId: Long?): Long {
        val id = database.bookFileDao().insert(fileRow(uri, volumeId))
        progress.save(ReadingProgressEntity(id, "{}", null, 0.1, 0, Instant.fromEpochSeconds(1)))
        return id
    }

    private suspend fun saveProgress(number: Int, progression: Double) {
        val current = checkNotNull(progress.byFile(fileOf(number)))
        progress.save(current.copy(progression = progression))
    }

    private suspend fun List<Long>.statuses() = map { dao.volume(it)?.readingStatus }

    private suspend fun List<Long>.status(number: Int) = statuses()[number - 1]
}
