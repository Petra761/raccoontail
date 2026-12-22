package app.raccoontail.data.series

import androidx.room.withTransaction
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.SeriesWithVolumes
import app.raccoontail.data.database.VolumeWithLastRead
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.Series
import app.raccoontail.domain.Volume
import app.raccoontail.domain.advancedTo
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map

/** Las series y los tomos del estante. */
class SeriesRepository @Inject constructor(private val database: RaccoonTailDatabase) {
    private val dao = database.seriesDao()

    /** Se actualiza sola con cada cambio en la colección o en el progreso. */
    val series: Flow<List<Series>> =
        dao.observeAll().map { rows -> rows.map { it.toSeries() } }

    /** Estado que eligió el usuario. */
    suspend fun setStatus(volumeId: Long, status: ReadingStatus) =
        dao.updateStatus(volumeId, status, manually = true)

    /** Estado que cambia la app al leer: solo avanza (ver [advancedTo]). */
    suspend fun advanceStatus(volumeId: Long, status: ReadingStatus) {
        // Transacción: nadie puede cambiar el estado entre leerlo y escribirlo.
        database.withTransaction {
            val current = dao.volume(volumeId)?.readingStatus ?: return@withTransaction
            val advanced = current.advancedTo(status)
            if (advanced != current) dao.updateStatus(volumeId, advanced, manually = false)
        }
    }
}

private fun SeriesWithVolumes.toSeries() = Series(
    id = series.id,
    kind = series.kind,
    primaryTitle = series.primaryTitle,
    volumes = volumes.map { it.toVolume() }
)

private fun VolumeWithLastRead.toVolume() = Volume(
    id = volume.id,
    number = volume.number,
    title = volume.title,
    status = volume.readingStatus,
    lastReadAt = lastReadAt
)
