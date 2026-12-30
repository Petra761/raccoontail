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

    /** Por dónde se iba en el último archivo que se leyó de ese tomo. */
    @Query(
        """
        SELECT reading_progress.* FROM reading_progress
        JOIN book_file ON book_file.id = file_id
        WHERE volume_id = :volumeId
        ORDER BY updated_at DESC
        LIMIT 1
        """
    )
    suspend fun latestOfVolume(volumeId: Long): ReadingProgressEntity?

    @Query("SELECT * FROM reading_progress")
    suspend fun all(): List<ReadingProgressEntity>

    @Query("DELETE FROM reading_progress WHERE file_id IN (:fileIds)")
    suspend fun delete(fileIds: List<Long>)

    @Query(
        """
        SELECT reading_progress.* FROM reading_progress
        JOIN book_file ON book_file.id = file_id WHERE volume_id = :volumeId
        """
    )
    suspend fun ofVolume(volumeId: Long): List<ReadingProgressEntity>

    /** El tiempo leído de un tomo, sumando todos sus archivos. */
    @Query(
        """
        SELECT COALESCE(SUM(active_reading_ms), 0) FROM reading_progress
        JOIN book_file ON book_file.id = file_id WHERE volume_id = :volumeId
        """
    )
    suspend fun activeReadingOfVolume(volumeId: Long): Long

    @Query(
        """
        UPDATE reading_progress SET active_reading_ms = active_reading_ms + :milliseconds
        WHERE file_id = :fileId
        """
    )
    suspend fun addActiveReading(fileId: Long, milliseconds: Long)

    @Query("UPDATE reading_progress SET active_reading_ms = :milliseconds WHERE file_id = :fileId")
    suspend fun setActiveReading(fileId: Long, milliseconds: Long)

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
