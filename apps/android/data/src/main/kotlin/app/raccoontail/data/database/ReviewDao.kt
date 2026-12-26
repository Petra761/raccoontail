package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Embedded
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Update
import app.raccoontail.data.review.FileToImport
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.domain.PendingBook
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** Un libro en revisión y, si se propone una obra del catálogo, lo que se guardó de ella. */
data class PendingBookRow(@Embedded val book: PendingBook, val workJson: String?)

/** Una serie del estante con una sugerencia del catálogo sin responder. */
data class SuggestionRow(
    val seriesId: Long,
    val seriesTitle: String,
    val entryId: Long?,
    val workJson: String?,
    val optionCount: Int
)

/** Consultas de la importación y la lista de revisión. */
@Dao
interface ReviewDao {
    @Insert
    suspend fun insert(item: ReviewItemEntity): Long

    @Update
    suspend fun update(item: ReviewItemEntity)

    @Query("SELECT * FROM review_item WHERE file_id = :fileId")
    suspend fun byFile(fileId: Long): ReviewItemEntity?

    @Query("DELETE FROM review_item WHERE file_id = :fileId")
    suspend fun delete(fileId: Long)

    @Query("UPDATE review_item SET status = :status, updated_at = :at WHERE file_id = :fileId")
    suspend fun updateStatus(fileId: Long, status: ReviewStatus, at: Instant)

    /** Lo aprobado sin catálogo queda marcado, para poder sugerir el título más adelante. */
    @Query(
        """
        UPDATE review_item SET
            status = 'APPROVED',
            approved_offline = chosen_catalog_entry_id IS NULL,
            updated_at = :at
        WHERE file_id = :fileId
        """
    )
    suspend fun markApproved(fileId: Long, at: Instant)

    /** Libros nuevos de las carpetas que todavía no se han abierto para ver qué son. */
    @Query(
        """
        SELECT
            book_file.id AS id,
            document_uri AS uri,
            file_name AS fileName,
            relative_path AS relativePath,
            watched_folder.display_name AS watchedFolderName,
            fingerprint
        FROM book_file JOIN watched_folder ON watched_folder.id = folder_id
        WHERE $WAITS_FOR_USER
            AND NOT EXISTS (SELECT 1 FROM review_item WHERE file_id = book_file.id)
        ORDER BY relative_path COLLATE NOCASE
        """
    )
    fun observeFilesToImport(): Flow<List<FileToImport>>

    /**
     * El archivo del que [fileId] es copia exacta: está en una carpeta y, si tampoco está
     * aprobado, llegó antes a la revisión.
     */
    @Query(
        """
        SELECT original.id FROM book_file
        JOIN book_file AS original ON original.fingerprint = book_file.fingerprint
        LEFT JOIN review_item ON review_item.file_id = original.id
        WHERE book_file.id = :fileId AND original.id != :fileId
            AND original.presence = 'PRESENT' AND original.folder_id IS NOT NULL
            AND original.ignored_reason IS NULL
            AND (
                original.volume_id IS NOT NULL
                OR (review_item.id IS NOT NULL AND review_item.duplicate_of_file_id IS NULL)
            )
        ORDER BY original.volume_id IS NULL, original.id
        LIMIT 1
        """
    )
    suspend fun originalOf(fileId: Long): Long?

    /** Los libros de las carpetas que esperan la decisión del usuario. */
    @Query(PENDING)
    fun observePending(): Flow<List<PendingBookRow>>

    @Query(PENDING)
    suspend fun pending(): List<PendingBookRow>

    @Query(
        """
        SELECT id AS fileId, file_name AS fileName, ignored_reason AS reason FROM book_file
        WHERE ignored_reason IS NOT NULL AND presence = 'PRESENT' AND folder_id IS NOT NULL
        ORDER BY file_name COLLATE NOCASE
        """
    )
    fun observeIgnored(): Flow<List<IgnoredFile>>

    /** Series aprobadas sin catálogo que nunca se han consultado. */
    @Query(
        """
        SELECT * FROM series WHERE catalog_entry_id IS NULL
            AND EXISTS (
                SELECT 1 FROM $ITEMS_OF_SERIES
                WHERE volume.series_id = series.id AND item.status = 'APPROVED'
                    AND item.approved_offline = 1 AND item.last_lookup_at IS NULL
            )
            AND NOT EXISTS (
                SELECT 1 FROM $ITEMS_OF_SERIES
                WHERE volume.series_id = series.id
                    AND item.status IN ('SUGGESTION', 'DISMISSED')
            )
        ORDER BY id
        """
    )
    suspend fun seriesToLookUp(): List<SeriesEntity>

    /** Lo que se guardó al revisar cada archivo de una serie del estante. */
    @Query("SELECT item.* FROM $ITEMS_OF_SERIES WHERE volume.series_id = :seriesId")
    suspend fun itemsOfSeries(seriesId: Long): List<ReviewItemEntity>

    /** Una sugerencia por serie, aunque la tengan todos sus archivos. */
    @Query(
        """
        SELECT
            series.id AS seriesId,
            series.primary_title AS seriesTitle,
            entry.id AS entryId,
            entry.payload_json AS workJson,
            COUNT(DISTINCT review_match.catalog_entry_id) AS optionCount
        FROM $ITEMS_OF_SERIES
        JOIN series ON series.id = volume.series_id
        LEFT JOIN catalog_entry AS entry ON entry.id = item.chosen_catalog_entry_id
        LEFT JOIN review_match ON review_match.review_item_id = item.id
        WHERE item.status = 'SUGGESTION'
        GROUP BY series.id
        ORDER BY series.primary_title COLLATE NOCASE
        """
    )
    fun observeSuggestions(): Flow<List<SuggestionRow>>

    private companion object {
        const val ITEMS_OF_SERIES = """
            review_item AS item
            JOIN book_file ON book_file.id = item.file_id
            JOIN volume ON volume.id = book_file.volume_id
        """

        const val WAITS_FOR_USER = """
            book_file.presence = 'PRESENT' AND book_file.folder_id IS NOT NULL
            AND book_file.volume_id IS NULL AND book_file.ignored_reason IS NULL
        """

        // La copia se compara otra vez: el original pudo cambiar o irse desde que se importó.
        const val PENDING = """
            SELECT
                book_file.id AS fileId,
                book_file.document_uri AS uri,
                book_file.file_name AS fileName,
                COALESCE(item.proposed_title, book_file.file_name) AS title,
                item.proposed_volume_number AS volumeNumber,
                COALESCE(item.proposed_kind, 'OTHER') AS kind,
                item.proposed_author AS author,
                book_file.language AS language,
                COALESCE(item.proposed_cover_path, entry.cover_path) AS coverPath,
                item.needs_check AS needsCheck,
                original.file_name AS copyOf,
                item.unreadable_reason AS unreadableReason,
                NULL AS secondTitle,
                item.chosen_catalog_entry_id AS catalogEntryId,
                entry.source AS catalogSource,
                CASE item.status
                    WHEN 'PENDING_LOOKUP' THEN 'WAITING'
                    WHEN 'LOOKUP_FAILED' THEN 'FAILED'
                    ELSE 'DONE'
                END AS lookup,
                (SELECT COUNT(*) FROM review_match WHERE review_item_id = item.id) AS optionCount,
                entry.payload_json AS workJson
            FROM review_item AS item
            JOIN book_file ON book_file.id = item.file_id
            LEFT JOIN catalog_entry AS entry ON entry.id = item.chosen_catalog_entry_id
            LEFT JOIN book_file AS original ON original.id = item.duplicate_of_file_id
                AND original.fingerprint = book_file.fingerprint
                AND original.presence = 'PRESENT'
                AND original.ignored_reason IS NULL
            WHERE $WAITS_FOR_USER
            ORDER BY book_file.file_name COLLATE NOCASE, book_file.id
        """
    }
}
