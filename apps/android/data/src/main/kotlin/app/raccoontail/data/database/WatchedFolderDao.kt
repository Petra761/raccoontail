package app.raccoontail.data.database

import androidx.room.Dao
import androidx.room.Insert
import androidx.room.Query
import app.raccoontail.data.folders.WatchedFolder
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/** Consultas de las carpetas que eligió el usuario. */
@Dao
interface WatchedFolderDao {
    @Insert
    suspend fun insert(folder: WatchedFolderEntity): Long

    /** Avisa otra vez cada vez que cambia una carpeta o sus archivos. */
    @Query(ALL_FOLDERS)
    fun observeAll(): Flow<List<WatchedFolder>>

    @Query(ALL_FOLDERS)
    suspend fun all(): List<WatchedFolder>

    @Query("SELECT display_name FROM watched_folder WHERE id = :folderId")
    suspend fun name(folderId: Long): String?

    @Query("SELECT EXISTS (SELECT 1 FROM watched_folder WHERE id = :folderId)")
    suspend fun exists(folderId: Long): Boolean

    @Query(
        """
        UPDATE watched_folder
        SET tree_uri = :treeUri, display_name = :name, has_access = 1, last_scanned_at = NULL
        WHERE id = :folderId
        """
    )
    suspend fun chooseAgain(folderId: Long, treeUri: String, name: String)

    @Query("UPDATE watched_folder SET has_access = 0 WHERE id = :folderId")
    suspend fun markWithoutAccess(folderId: Long)

    @Query("UPDATE watched_folder SET has_access = 1, last_scanned_at = :at WHERE id = :folderId")
    suspend fun markScanned(folderId: Long, at: Instant)

    @Query("DELETE FROM watched_folder WHERE id = :folderId")
    suspend fun delete(folderId: Long)

    private companion object {
        const val ALL_FOLDERS = """
            SELECT
                id,
                tree_uri AS treeUri,
                display_name AS name,
                has_access AS hasAccess,
                (
                    SELECT COUNT(*) FROM book_file
                    WHERE folder_id = watched_folder.id AND presence = 'PRESENT'
                ) AS bookCount,
                last_scanned_at AS lastScannedAt
            FROM watched_folder
            ORDER BY display_name COLLATE NOCASE
        """
    }
}
