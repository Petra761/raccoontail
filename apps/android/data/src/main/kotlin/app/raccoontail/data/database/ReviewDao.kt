package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.raccoontail.data.review.FileToImport
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** Consultas de la importación y la lista de revisión. */
@Dao
interface ReviewDao {
    @Insert
    suspend fun insert(item: ReviewItemEntity): Long

    @Query("SELECT * FROM review_item WHERE file_id = :fileId")
    suspend fun byFile(fileId: Long): ReviewItemEntity?

    @Query("DELETE FROM review_item WHERE file_id = :fileId")
    suspend fun delete(fileId: Long)

    @Query("UPDATE review_item SET status = :status, updated_at = :at WHERE file_id = :fileId")
    suspend fun updateStatus(fileId: Long, status: ReviewStatus, at: Instant)

    /** Lo aprobado sin catálogo queda marcado, para poder sugerir el título más adelante. */
    @Query(
        """
        UPDATE review_item SET status = 'APPROVED', approved_offline = 1, updated_at = :at
        WHERE file_id = :fileId
        """
    )
    suspend fun markApproved(fileId: Long, at: Instant)

    @Query(
        """
        UPDATE review_item SET
            proposed_title = :title,
            proposed_kind = :kind,
            proposed_author = :author,
            proposed_volume_number = :volumeNumber,
            needs_check = :needsCheck,
            updated_at = :at
        WHERE file_id = :fileId
        """
    )
    suspend fun updateProposal(
        fileId: Long,
        title: String,
        kind: SeriesKind,
        author: String?,
        volumeNumber: Double?,
        needsCheck: Boolean,
        at: Instant
    )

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
    fun observePending(): Flow<List<PendingBook>>

    @Query(PENDING)
    suspend fun pending(): List<PendingBook>

    @Query(
        """
        SELECT id AS fileId, file_name AS fileName, ignored_reason AS reason FROM book_file
        WHERE ignored_reason IS NOT NULL AND presence = 'PRESENT' AND folder_id IS NOT NULL
        ORDER BY file_name COLLATE NOCASE
        """
    )
    fun observeIgnored(): Flow<List<IgnoredFile>>

    private companion object {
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
                item.proposed_cover_path AS coverPath,
                item.needs_check AS needsCheck,
                original.file_name AS copyOf,
                item.unreadable_reason AS unreadableReason
            FROM review_item AS item
            JOIN book_file ON book_file.id = item.file_id
            LEFT JOIN book_file AS original ON original.id = item.duplicate_of_file_id
                AND original.fingerprint = book_file.fingerprint
                AND original.presence = 'PRESENT'
                AND original.ignored_reason IS NULL
            WHERE $WAITS_FOR_USER
            ORDER BY book_file.file_name COLLATE NOCASE, book_file.id
        """
    }
}
