package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import kotlin.time.Instant

@Dao
interface BookFileDao {
    @Insert
    suspend fun insert(file: BookFileEntity): Long

    @Query("SELECT * FROM book_file WHERE document_uri = :documentUri")
    suspend fun byUri(documentUri: String): BookFileEntity?

    /**
     * Guarda lo que Android sabe del archivo; lo que venga vacío no cambia. La ruta de un
     * archivo suelto es solo su nombre.
     */
    @Query(
        """
        UPDATE book_file SET
            file_name = COALESCE(:name, file_name),
            relative_path =
                CASE WHEN folder_id IS NULL THEN COALESCE(:name, relative_path)
                ELSE relative_path END,
            size_bytes = COALESCE(:sizeBytes, size_bytes),
            last_modified_at = COALESCE(:modifiedAt, last_modified_at)
        WHERE document_uri = :documentUri
        """
    )
    suspend fun updateDetails(
        documentUri: String,
        name: String?,
        sizeBytes: Long?,
        modifiedAt: Instant?
    )

    /** Guarda el título que el archivo trae por dentro. */
    @Query("UPDATE book_file SET embedded_title = :title WHERE id = :fileId")
    suspend fun updateTitle(fileId: Long, title: String)
}
