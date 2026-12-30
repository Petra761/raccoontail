package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.OnConflictStrategy
import androidx.room.Query
import kotlinx.coroutines.flow.Flow

/** Consultas de los marcadores. */
@Dao
interface BookmarkDao {
    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    /** Los que ya están se dejan como están. */
    @Insert(onConflict = OnConflictStrategy.IGNORE)
    suspend fun insertMissing(bookmarks: List<BookmarkEntity>)

    @Query("DELETE FROM bookmark WHERE id IN (:ids)")
    suspend fun delete(ids: List<Long>)

    @Query("DELETE FROM bookmark WHERE file_id IN (:fileIds)")
    suspend fun deleteOfFiles(fileIds: List<Long>)

    /** Los de un archivo, buscado también por su dirección anterior. */
    @Query(
        """
        SELECT * FROM bookmark
        WHERE file_id = (
            SELECT id FROM book_file
            WHERE document_uri = :documentUri
                OR id = (SELECT file_id FROM previous_address WHERE document_uri = :documentUri)
            ORDER BY document_uri = :documentUri DESC
            LIMIT 1
        )
        """
    )
    fun observeByUri(documentUri: String): Flow<List<BookmarkEntity>>

    @Query("SELECT * FROM bookmark WHERE file_id = :fileId")
    suspend fun byFile(fileId: Long): List<BookmarkEntity>

    @Query(
        """
        SELECT COUNT(*) FROM bookmark JOIN book_file ON book_file.id = bookmark.file_id
        WHERE volume_id = :volumeId
        """
    )
    suspend fun countOfVolume(volumeId: Long): Int

    @Query("SELECT * FROM bookmark ORDER BY id")
    suspend fun all(): List<BookmarkEntity>

    /** Pasa los marcadores de un archivo a otro igual. */
    @Query("UPDATE bookmark SET file_id = :toFileId WHERE file_id = :fromFileId")
    suspend fun moveAll(fromFileId: Long, toFileId: Long)
}
