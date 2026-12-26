package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Query

/** Consultas de las direcciones que tuvieron los archivos antes de moverse. */
@Dao
interface PreviousAddressDao {
    /** Direcciones que tuvo el archivo, de la más nueva a la más vieja. */
    @Query("SELECT document_uri FROM previous_address WHERE file_id = :fileId ORDER BY rowid DESC")
    suspend fun ofFile(fileId: Long): List<String>

    /** Pasa las direcciones de un archivo a otro igual. */
    @Query("UPDATE previous_address SET file_id = :toFileId WHERE file_id = :fromFileId")
    suspend fun moveAll(fromFileId: Long, toFileId: Long)

    @Query("DELETE FROM previous_address WHERE document_uri = :documentUri")
    suspend fun delete(documentUri: String)
}
