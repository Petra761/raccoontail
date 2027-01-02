package app.raccoontail.data.database

import androidx.room.ColumnInfo
import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Junction
import androidx.room.Query
import androidx.room.Relation
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.ReadingStatus
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** Una serie del estante con sus títulos, sus tomos y los archivos de cada uno. */
data class ShelfSeriesRow(
    @Embedded val series: SeriesEntity,
    @Relation(parentColumn = "id", entityColumn = "series_id")
    val otherTitles: List<SeriesTitleEntity>,
    @Relation(entity = VolumeEntity::class, parentColumn = "id", entityColumn = "series_id")
    val volumes: List<ShelfVolumeRow>,
    /** El catálogo de su obra. Está vacía si no se ha identificado. */
    @Relation(
        entity = CatalogEntryEntity::class,
        parentColumn = "catalog_entry_id",
        entityColumn = "id",
        projection = ["source"]
    )
    val catalogSources: List<CatalogSource>,
    @Relation(
        entity = AuthorEntity::class,
        parentColumn = "id",
        entityColumn = "id",
        associateBy =
            Junction(
                SeriesAuthorEntity::class,
                parentColumn = "series_id",
                entityColumn = "author_id"
            ),
        projection = ["name"]
    )
    val authors: List<String>
)

data class ShelfVolumeRow(
    @Embedded val volume: VolumeEntity,
    @Relation(entity = BookFileEntity::class, parentColumn = "id", entityColumn = "volume_id")
    val files: List<ShelfFileRow>
)

data class ShelfFileRow(
    @Embedded val file: BookFileEntity,
    @Relation(parentColumn = "id", entityColumn = "file_id")
    val progress: ReadingProgressEntity?,
    @Relation(
        entity = BookmarkEntity::class,
        parentColumn = "id",
        entityColumn = "file_id",
        projection = ["id"]
    )
    val bookmarkIds: List<Long>
)

/** Un tomo al que le falta el color del lomo, con la portada de la que sale. */
data class VolumeWithoutSpine(val id: Long, @ColumnInfo(name = "cover_path") val coverPath: String?)

/** Consultas de series y tomos. Room escribe el código a partir de cada anotación. */
@Dao
interface SeriesDao {
    @Insert
    suspend fun insert(series: SeriesEntity): Long

    @Insert
    suspend fun insert(volume: VolumeEntity): Long

    /** Avisa otra vez cada vez que cambia una serie, un tomo o su progreso. */
    @Transaction
    @Query("SELECT * FROM series")
    fun observeShelf(): Flow<List<ShelfSeriesRow>>

    @Transaction
    @Query("SELECT * FROM series")
    suspend fun shelf(): List<ShelfSeriesRow>

    /**
     * La serie del archivo que está en [documentUri] o, si ya no hay ninguno, del que estuvo
     * ahí antes. Avisa otra vez con cada cambio, como [observeShelf].
     */
    @Transaction
    @Query(
        """
        SELECT series.* FROM series
        JOIN volume ON volume.series_id = series.id
        JOIN book_file ON book_file.volume_id = volume.id
        WHERE book_file.id = (
            SELECT id FROM book_file
            WHERE document_uri = :documentUri
                OR id = (SELECT file_id FROM previous_address WHERE document_uri = :documentUri)
            ORDER BY document_uri = :documentUri DESC
            LIMIT 1
        )
        """
    )
    fun observeSeriesOfFile(documentUri: String): Flow<ShelfSeriesRow?>

    @Insert
    suspend fun insertTitles(titles: List<SeriesTitleEntity>): List<Long>

    @Query("DELETE FROM series_title WHERE id IN (:titleIds)")
    suspend fun deleteTitles(titleIds: List<Long>)

    @Query("INSERT OR IGNORE INTO author (name) VALUES (:name)")
    suspend fun insertAuthor(name: String)

    @Query(
        """
        INSERT OR IGNORE INTO series_author (series_id, author_id)
        SELECT :seriesId, id FROM author WHERE name = :name
        """
    )
    suspend fun linkAuthor(seriesId: Long, name: String)

    @Query("DELETE FROM series_author WHERE series_id = :seriesId")
    suspend fun unlinkAuthors(seriesId: Long)

    @Query(
        """
        SELECT name FROM author JOIN series_author ON author_id = author.id
        WHERE series_id = :seriesId
        """
    )
    suspend fun authors(seriesId: Long): List<String>

    /** El tomo con ese número. Con `null`, el que no tiene. */
    @Query("SELECT * FROM volume WHERE series_id = :seriesId AND number IS :number LIMIT 1")
    suspend fun volume(seriesId: Long, number: Double?): VolumeEntity?

    @Query(
        "SELECT EXISTS (SELECT 1 FROM volume WHERE series_id = :seriesId AND cover_path IS NULL)"
    )
    suspend fun hasVolumeWithoutCover(seriesId: Long): Boolean

    @Query("SELECT COUNT(*) FROM book_file WHERE volume_id = :volumeId")
    suspend fun fileCount(volumeId: Long): Int

    @Update
    suspend fun update(volume: VolumeEntity)

    @Update
    suspend fun update(series: SeriesEntity)

    @Upsert
    suspend fun upsert(series: SeriesEntity)

    @Upsert
    suspend fun upsertTitles(titles: List<SeriesTitleEntity>)

    @Upsert
    suspend fun upsertVolumes(volumes: List<VolumeEntity>)

    @Query("UPDATE series SET is_favorite = :favorite WHERE id = :seriesId")
    suspend fun updateFavorite(seriesId: Long, favorite: Boolean)

    @Query("UPDATE series SET catalog_entry_id = :entryId WHERE id = :seriesId")
    suspend fun updateCatalogEntry(seriesId: Long, entryId: Long?)

    /** Es `null` si la serie no existe. */
    @Query("SELECT is_favorite FROM series WHERE id = :seriesId")
    suspend fun isFavorite(seriesId: Long): Boolean?

    /** El nombre principal de una serie. */
    @Query("SELECT primary_title FROM series WHERE id = :seriesId")
    suspend fun title(seriesId: Long): String?

    /** Borra la serie con los tomos que le queden. Devuelve cuántas borró. */
    @Query("DELETE FROM series WHERE id = :seriesId")
    suspend fun delete(seriesId: Long): Int

    /**
     * Pone la portada de la obra a los tomos que no tienen ninguna y completa las que venían de
     * ella. Los que esperan la de su archivo se quedan esperando.
     */
    @Query(
        """
        UPDATE volume SET cover_path = :path, cover_source = 'CATALOG', spine_color = NULL
        WHERE ((cover_path IS NULL AND cover_source IS NULL) OR (cover_source = 'CATALOG' AND $IS_INCOMPLETE))
            AND series_id IN (SELECT id FROM series WHERE catalog_entry_id = :entryId)
        """
    )
    suspend fun fillCovers(entryId: Long, path: String)

    /** Cambia la portada de un tomo. El color del lomo queda por calcular. */
    @Query(
        """
        UPDATE volume SET cover_path = :path, cover_source = :source, spine_color = NULL
        WHERE id = :volumeId
        """
    )
    suspend fun updateCover(volumeId: Long, path: String?, source: CoverSource?)

    /** Avisa otra vez cada vez que entra un tomo o cambia una portada. */
    @Query("SELECT id, cover_path FROM volume WHERE spine_color IS NULL")
    fun observeWithoutSpineColor(): Flow<List<VolumeWithoutSpine>>

    /** Solo si su portada sigue siendo [coverPath]: pudo cambiar mientras se calculaba. */
    @Query(
        """
        UPDATE volume SET spine_color = :color, accent_color = :accent
        WHERE id = :volumeId AND cover_path IS :coverPath
        """
    )
    suspend fun saveSpineColor(volumeId: Long, coverPath: String?, color: Int, accent: Int?)

    /** Borra los tomos de la lista que se quedaron sin archivos. */
    @Query(
        """
        DELETE FROM volume WHERE id IN (:volumeIds)
            AND NOT EXISTS (SELECT 1 FROM book_file WHERE volume_id = volume.id)
        """
    )
    suspend fun deleteEmptyVolumes(volumeIds: List<Long>)

    /** Borra las series de la lista que se quedaron sin tomos. */
    @Query(
        """
        DELETE FROM series WHERE id IN (:seriesIds)
            AND NOT EXISTS (SELECT 1 FROM volume WHERE series_id = series.id)
        """
    )
    suspend fun deleteEmptySeries(seriesIds: List<Long>)

    @Query("SELECT * FROM volume WHERE id = :volumeId")
    suspend fun volume(volumeId: Long): VolumeEntity?

    @Query("SELECT * FROM volume WHERE series_id = :seriesId")
    suspend fun volumesOf(seriesId: Long): List<VolumeEntity>

    @Query(
        """
        UPDATE volume SET
            reading_status = :status,
            status_set_manually = :manually,
            status_changed_at = :at
        WHERE id = :volumeId
        """
    )
    suspend fun updateStatus(volumeId: Long, status: ReadingStatus, manually: Boolean, at: Instant?)

    @Query("UPDATE volume SET last_read_file_id = :fileId WHERE id = :volumeId")
    suspend fun updateLastReadFile(volumeId: Long, fileId: Long)

    /** El tomo que mostraba el progreso de un archivo pasa a mostrar el de otro igual. */
    @Query("UPDATE volume SET last_read_file_id = :toFileId WHERE last_read_file_id = :fromFileId")
    suspend fun replaceLastReadFile(fromFileId: Long, toFileId: Long)

    /** Completa la portada de un tomo con [path]. Si ya lleva otra, no hace nada. */
    @Query(
        """
        UPDATE volume SET cover_path = :path, spine_color = NULL
        WHERE id = :volumeId AND $IS_INCOMPLETE
        """
    )
    suspend fun completeCover(volumeId: Long, path: String)

    @Query("SELECT catalog_entry_id FROM series WHERE id = :seriesId")
    suspend fun catalogEntryId(seriesId: Long): Long?

    /** Los tomos recuperados de un respaldo que aún esperan su portada completa. */
    @Query("SELECT * FROM volume WHERE $IS_INCOMPLETE")
    suspend fun withIncompleteCover(): List<VolumeEntity>

    private companion object {
        // Lleva la miniatura, o nada si no cabía en el respaldo: entonces solo se sabe de dónde
        // venía. El guion bajo es un comodín de LIKE: GLOB no lo confunde.
        const val IS_INCOMPLETE =
            "(cover_path GLOB '*/${CoverFiles.THUMBNAIL_PREFIX}*' " +
                "OR (cover_path IS NULL AND cover_source IS NOT NULL))"
    }
}
