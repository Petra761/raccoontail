package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query

/** Consultas de los marcadores. */
@Dao
interface BookmarkDao {
    @Insert
    suspend fun insert(bookmark: BookmarkEntity): Long

    @Query("SELECT * FROM bookmark WHERE file_id = :fileId")
    suspend fun byFile(fileId: Long): List<BookmarkEntity>

    /** Pasa los marcadores de un archivo a otro igual. */
    @Query("UPDATE bookmark SET file_id = :toFileId WHERE file_id = :fromFileId")
    suspend fun moveAll(fromFileId: Long, toFileId: Long)
}
