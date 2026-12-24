package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.SeriesKind

/** Las respuestas guardadas de los catálogos y las opciones de cada libro. */
@Dao
interface CatalogDao {
    @Insert
    suspend fun insert(entry: CatalogEntryEntity): Long

    @Update
    suspend fun update(entry: CatalogEntryEntity)

    @Query("SELECT * FROM catalog_entry WHERE id = :entryId")
    suspend fun byId(entryId: Long): CatalogEntryEntity?

    @Query("SELECT * FROM catalog_entry WHERE source = :source AND external_id = :externalId")
    suspend fun bySource(source: CatalogSource, externalId: String): CatalogEntryEntity?

    @Query("SELECT * FROM catalog_entry WHERE kind = :kind")
    suspend fun ofKind(kind: SeriesKind): List<CatalogEntryEntity>

    @Query("UPDATE catalog_entry SET cover_path = :path WHERE id = :entryId")
    suspend fun updateCover(entryId: Long, path: String)

    @Insert
    suspend fun insertMatches(matches: List<ReviewMatchEntity>)

    @Query("DELETE FROM review_match WHERE review_item_id = :itemId")
    suspend fun deleteMatches(itemId: Long)

    /** Las obras que pueden ser alguno de esos archivos, de más a menos parecida. */
    @Query(
        """
        SELECT catalog_entry.* FROM catalog_entry
        JOIN review_match ON catalog_entry_id = catalog_entry.id
        JOIN review_item ON review_item.id = review_item_id
        WHERE file_id IN (:fileIds)
        GROUP BY catalog_entry.id
        ORDER BY MAX(score) DESC, catalog_entry.id
        """
    )
    suspend fun optionsFor(fileIds: List<Long>): List<CatalogEntryEntity>
}
