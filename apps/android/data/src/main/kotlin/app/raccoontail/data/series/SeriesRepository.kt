package app.raccoontail.data.series

import androidx.room.withTransaction
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.SeriesWithVolumes
import app.raccoontail.data.database.ShelfFileRow
import app.raccoontail.data.database.ShelfSeriesRow
import app.raccoontail.data.database.VolumeWithLastRead
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.Series
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.Volume
import app.raccoontail.domain.advancedTo
import app.raccoontail.domain.secondTitleFor
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Las series y los tomos del estante. */
class SeriesRepository @Inject constructor(private val database: RaccoonTailDatabase) {
    private val dao = database.seriesDao()

    /** Se actualiza sola con cada cambio en la colección o en el progreso. */
    val series: Flow<List<Series>> =
        dao.observeAll().map { rows -> rows.map { it.toSeries() } }

    /** Las mismas series con sus archivos y todos sus títulos. */
    val shelf: Flow<List<ShelfSeries>> =
        dao.observeShelf().map { rows -> rows.map { it.toShelfSeries() } }.distinctUntilChanged()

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

internal fun ShelfSeriesRow.toShelfSeries() = ShelfSeries(
    id = series.id,
    title = series.primaryTitle,
    otherTitles = otherTitles.map { it.title },
    kind = series.kind,
    secondTitle =
        secondTitleFor(
            series.primaryTitle,
            otherTitles.map { CatalogTitle(it.title, it.titleType) }
        ),
    catalogEntryId = series.catalogEntryId,
    catalogSource = catalogSources.firstOrNull(),
    volumes =
        volumes
            .sortedWith(compareBy(nullsLast()) { it.volume.number })
            .map { row ->
                ShelfVolume(
                    id = row.volume.id,
                    number = row.volume.number,
                    files = row.files.map { it.toShelfFile() },
                    coverPath = row.volume.coverPath
                )
            }
)

private fun ShelfFileRow.toShelfFile() = ShelfFile(
    fileId = file.id,
    uri = file.documentUri,
    fileName = file.fileName,
    language = file.language,
    isMissing = file.presence == FilePresence.MISSING,
    progression = progress?.progression,
    lastReadAt = progress?.updatedAt,
    bookmarkCount = bookmarkIds.size
)

private fun VolumeWithLastRead.toVolume() = Volume(
    id = volume.id,
    number = volume.number,
    title = volume.title,
    status = volume.readingStatus,
    lastReadAt = lastReadAt
)
