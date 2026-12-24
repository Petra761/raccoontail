package app.raccoontail.data.series

import androidx.room.withTransaction
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ShelfFileRow
import app.raccoontail.data.database.ShelfSeriesRow
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.advancedTo
import app.raccoontail.domain.secondTitleFor
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/** Las series y los tomos del estante. */
class SeriesRepository @Inject constructor(private val database: RaccoonTailDatabase) {
    private val dao = database.seriesDao()

    /** Se actualiza solo con cada cambio en la colección o en el progreso. */
    val shelf: Flow<List<ShelfSeries>> =
        dao.observeShelf().map { rows -> rows.map { it.toShelfSeries() } }.distinctUntilChanged()

    suspend fun setFavorite(seriesId: Long, favorite: Boolean) =
        dao.updateFavorite(seriesId, favorite)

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
    authors = authors,
    isFavorite = series.isFavorite,
    volumes =
        volumes
            .sortedWith(compareBy(nullsLast()) { it.volume.number })
            .map { row ->
                ShelfVolume(
                    id = row.volume.id,
                    number = row.volume.number,
                    files = row.files.map { it.toShelfFile() },
                    coverPath = row.volume.coverPath,
                    status = row.volume.readingStatus,
                    lastReadFileId = row.volume.lastReadFileId,
                    addedAt = row.volume.createdAt,
                    spineColor = row.volume.spineColor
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
