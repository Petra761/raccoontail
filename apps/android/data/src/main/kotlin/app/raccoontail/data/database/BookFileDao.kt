package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import androidx.room.Transaction
import androidx.room.Update
import androidx.room.Upsert
import app.raccoontail.domain.IgnoreReason
import kotlin.time.Instant

@Dao
interface BookFileDao {
    @Insert
    suspend fun insert(file: BookFileEntity): Long

    @Update
    suspend fun update(file: BookFileEntity)

    /** Guarda [file] en [newUri] y recuerda la dirección que tenía. */
    @Transaction
    suspend fun move(file: BookFileEntity, newUri: String) {
        update(file.copy(documentUri = newUri))
        if (file.documentUri != newUri) {
            savePreviousAddress(PreviousAddressEntity(file.documentUri, file.id))
        }
    }

    /** Si otro archivo estuvo antes en esa dirección, manda el último. */
    @Upsert
    suspend fun savePreviousAddress(address: PreviousAddressEntity)

    @Query("SELECT * FROM book_file WHERE volume_id = :volumeId")
    suspend fun ofVolume(volumeId: Long): List<BookFileEntity>

    /** Todos los que tienen huella, de más a menos útil si hay copias. */
    @Query("SELECT * FROM book_file WHERE fingerprint IS NOT NULL ORDER BY $MOST_VALUABLE_FIRST")
    suspend fun allWithFingerprint(): List<BookFileEntity>

    @Query("DELETE FROM book_file WHERE id = :fileId")
    suspend fun delete(fileId: Long)

    @Query("SELECT * FROM book_file WHERE id = :fileId")
    suspend fun byId(fileId: Long): BookFileEntity?

    /** Los archivos de todos los tomos de una serie. */
    @Query(
        """
        SELECT book_file.id FROM book_file JOIN volume ON volume.id = volume_id
        WHERE series_id = :seriesId
        """
    )
    suspend fun ofSeries(seriesId: Long): List<Long>

    /** Pone el archivo en un tomo. Con `null` lo saca del que tenía. */
    @Query("UPDATE book_file SET volume_id = :volumeId WHERE id = :fileId")
    suspend fun updateVolume(fileId: Long, volumeId: Long?)

    /** Lo ignora por [reason]. Con `null` deja de estar ignorado. */
    @Query(
        "UPDATE book_file SET ignored_reason = :reason, ignored_at = :at WHERE id = :fileId"
    )
    suspend fun updateIgnored(fileId: Long, reason: IgnoreReason?, at: Instant?)

    /** El archivo que está ahora en [documentUri], sin contar los que estuvieron antes. */
    @Query("SELECT * FROM book_file WHERE document_uri = :documentUri")
    suspend fun atUri(documentUri: String): BookFileEntity?

    /**
     * El archivo que está en [documentUri] o, si ya no hay ninguno, el que estuvo ahí antes
     * de moverse.
     */
    @Query(
        """
        SELECT * FROM book_file
        WHERE document_uri = :documentUri
            OR id = (SELECT file_id FROM previous_address WHERE document_uri = :documentUri)
        ORDER BY document_uri = :documentUri DESC
        LIMIT 1
        """
    )
    suspend fun byUri(documentUri: String): BookFileEntity?

    /**
     * Guarda lo que se sabe de un archivo suelto; lo que venga vacío no cambia. Si cambió de
     * tamaño o de fecha, la huella anterior ya no vale. Los archivos de las carpetas los pone
     * al día la revisión.
     */
    @Query(
        """
        UPDATE book_file SET
            file_name = COALESCE(:name, file_name),
            relative_path = COALESCE(:name, relative_path),
            fingerprint =
                COALESCE(
                    :fingerprint,
                    CASE WHEN size_bytes = COALESCE(:sizeBytes, size_bytes)
                        AND last_modified_at = COALESCE(:modifiedAt, last_modified_at)
                    THEN fingerprint END
                ),
            size_bytes = COALESCE(:sizeBytes, size_bytes),
            last_modified_at = COALESCE(:modifiedAt, last_modified_at)
        WHERE document_uri = :documentUri AND folder_id IS NULL
        """
    )
    suspend fun updateLooseDetails(
        documentUri: String,
        name: String?,
        sizeBytes: Long?,
        modifiedAt: Instant?,
        fingerprint: String?
    )

    /** Guarda el título que el archivo trae por dentro. */
    @Query("UPDATE book_file SET embedded_title = :title WHERE id = :fileId")
    suspend fun updateTitle(fileId: Long, title: String)

    @Query("SELECT * FROM book_file WHERE folder_id = :folderId AND presence = 'PRESENT'")
    suspend fun presentIn(folderId: Long): List<BookFileEntity>

    @Query(
        """
        UPDATE book_file SET presence = 'MISSING', missing_since = :since WHERE id = :fileId
        """
    )
    suspend fun markMissing(fileId: Long, since: Instant)

    @Transaction
    suspend fun markMissing(fileIds: List<Long>, since: Instant) =
        fileIds.forEach { markMissing(it, since) }

    /** Archivos sin sitio en ninguna carpeta: los no encontrados y los sueltos. */
    @Query("SELECT * FROM book_file WHERE presence = 'MISSING' OR folder_id IS NULL")
    suspend fun displaced(): List<BookFileEntity>

    /**
     * El archivo sin sitio que tiene esa huella. Si hay varios, el que más conviene
     * conservar: el que tiene tomo, el que no está ignorado o el que tiene progreso.
     */
    @Query(
        """
        SELECT * FROM book_file
        WHERE fingerprint = :fingerprint AND (presence = 'MISSING' OR folder_id IS NULL)
        ORDER BY $MOST_VALUABLE_FIRST
        LIMIT 1
        """
    )
    suspend fun displacedWith(fingerprint: String): BookFileEntity?

    /** El archivo con esa huella que está en una carpeta. Elige igual que [displacedWith]. */
    @Query(
        """
        SELECT * FROM book_file
        WHERE fingerprint = :fingerprint AND presence = 'PRESENT' AND folder_id IS NOT NULL
        ORDER BY $MOST_VALUABLE_FIRST
        LIMIT 1
        """
    )
    suspend fun presentWith(fingerprint: String): BookFileEntity?

    /**
     * El archivo con esa huella, esté donde esté. Prefiere el que está en una carpeta; si
     * hay varios, elige igual que [displacedWith].
     */
    @Query(
        """
        SELECT * FROM book_file
        WHERE fingerprint = :fingerprint
        ORDER BY presence = 'PRESENT' AND folder_id IS NOT NULL DESC, $MOST_VALUABLE_FIRST
        LIMIT 1
        """
    )
    suspend fun withFingerprint(fingerprint: String): BookFileEntity?

    @Query(
        """
        SELECT document_uri FROM book_file
        WHERE folder_id IS NULL AND presence = 'PRESENT' AND fingerprint IS NULL
        """
    )
    suspend fun looseWithoutFingerprint(): List<String>

    @Query("UPDATE book_file SET fingerprint = :fingerprint WHERE document_uri = :documentUri")
    suspend fun updateFingerprint(documentUri: String, fingerprint: String)

    private companion object {
        const val MOST_VALUABLE_FIRST = """
            volume_id IS NULL,
            ignored_reason IS NOT NULL,
            NOT EXISTS (SELECT 1 FROM reading_progress WHERE file_id = book_file.id),
            id
        """
    }
}
