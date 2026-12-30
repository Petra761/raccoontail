package app.raccoontail.data.series

import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ShelfFileRow
import app.raccoontail.data.database.ShelfSeriesRow
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.secondTitleFor
import javax.inject.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map

/**
 * Dónde está un archivo, o dónde estaba si ya no se encuentra.
 *
 * @property folderName la carpeta que eligió el usuario, o `null` si se abrió suelto.
 * @property relativePath su camino dentro de esa carpeta, con el nombre del archivo.
 */
data class FileLocation(val fileName: String, val folderName: String?, val relativePath: String)

/**
 * Cómo se llama un libro y cómo es por fuera.
 *
 * @property volumeNumber es `null` si no tiene tomo o no se sabe.
 * @property volumeId su tomo en el estante, o `null` si no está en él. Entonces tampoco se
 *   conocen sus colores.
 */
data class BookLabel(
    val title: String,
    val volumeNumber: Double?,
    val volumeId: Long? = null,
    val spineColor: Int? = null,
    val accentColor: Int? = null
)

/** Un libro que está en el estante: su tomo, y la serie con los demás. */
data class BookInLibrary(val series: ShelfSeries, val volume: ShelfVolume)

/** Las series y los tomos del estante. */
class SeriesRepository @Inject constructor(private val database: RaccoonTailDatabase) {
    private val dao = database.seriesDao()

    /** Se actualiza solo con cada cambio en la colección o en el progreso. */
    val shelf: Flow<List<ShelfSeries>> =
        dao.observeShelf().map { rows -> rows.map { it.toShelfSeries() } }.distinctUntilChanged()

    /**
     * El tomo del archivo que está o estuvo en [bookUri], con su serie. Se actualiza solo. Es
     * `null` si no está en el estante.
     */
    fun observeBook(bookUri: String): Flow<BookInLibrary?> = dao
        .observeSeriesOfFile(bookUri)
        .map { row ->
            val series = row?.toShelfSeries() ?: return@map null
            val fileId = database.bookFileDao().byUri(bookUri)?.id
            series.volumes
                .find { volume -> volume.files.any { it.fileId == fileId } }
                ?.let { volume -> BookInLibrary(series, volume) }
        }.distinctUntilChanged()

    suspend fun setFavorite(seriesId: Long, favorite: Boolean) =
        dao.updateFavorite(seriesId, favorite)

    suspend fun fileLocation(fileId: Long): FileLocation? {
        val file = database.bookFileDao().byId(fileId) ?: return null
        val folderName = file.folderId?.let { database.watchedFolderDao().name(it) }
        return FileLocation(file.fileName, folderName, file.relativePath)
    }

    /**
     * Serie y tomo del archivo que está o estuvo en [bookUri] o, si no está en el estante, su
     * propio título. Es `null` si la app no lo conoce.
     */
    suspend fun bookLabel(bookUri: String): BookLabel? {
        val file = database.bookFileDao().byUri(bookUri) ?: return null
        val volume = file.volumeId?.let { dao.volume(it) }
        val seriesTitle = volume?.let { dao.title(it.seriesId) }
        if (seriesTitle != null) {
            return BookLabel(
                title = seriesTitle,
                volumeNumber = volume.number,
                volumeId = volume.id,
                spineColor = volume.spineColor,
                accentColor = volume.accentColor
            )
        }
        // Un EPUB sin título se guarda con el título vacío.
        val ownTitle = file.embeddedTitle?.takeIf { it.isNotBlank() }
        return BookLabel(ownTitle ?: file.fileName.substringBeforeLast('.'), null)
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
                    spineColor = row.volume.spineColor,
                    accentColor = row.volume.accentColor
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
