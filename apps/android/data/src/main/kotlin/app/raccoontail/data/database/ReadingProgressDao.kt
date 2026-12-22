package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Query
import androidx.room.Upsert
import app.raccoontail.data.reading.LastBook
import kotlinx.coroutines.flow.Flow

@Dao
interface ReadingProgressDao {
    /** Crea el progreso del archivo o reemplaza el que tenía. */
    @Upsert
    suspend fun save(progress: ReadingProgressEntity)

    @Query("SELECT * FROM reading_progress WHERE file_id = :fileId")
    suspend fun byFile(fileId: Long): ReadingProgressEntity?

    /** El libro leído más recientemente. Sin título por dentro, da el nombre del archivo. */
    @Query(
        """
        SELECT
            book_file.document_uri AS uri,
            COALESCE(NULLIF(book_file.embedded_title, ''), book_file.file_name) AS title
        FROM reading_progress JOIN book_file ON book_file.id = reading_progress.file_id
        ORDER BY reading_progress.updated_at DESC
        LIMIT 1
        """
    )
    fun observeLastBook(): Flow<LastBook?>
}
