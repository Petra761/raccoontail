package app.raccoontail.data.folders

import androidx.room.withTransaction
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.WatchedFolderEntity
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow

/**
 * Carpeta que el usuario eligió para vigilar.
 *
 * @property treeUri dirección que dio el selector de carpetas de Android.
 * @property hasAccess `false` si ya no se puede leer: hay que volver a elegirla.
 * @property bookCount libros que hay ahora mismo en ella.
 * @property lastScannedAt última revisión completa, o `null` si aún no hubo ninguna.
 */
data class WatchedFolder(
    val id: Long,
    val treeUri: String,
    val name: String,
    val hasAccess: Boolean,
    val bookCount: Int,
    val lastScannedAt: Instant?
)

/**
 * Libro encontrado en una carpeta que el usuario todavía no aprobó.
 *
 * @property relativePath ruta dentro de la carpeta, con el nombre del archivo.
 */
data class NewFile(
    val uri: String,
    val name: String,
    val folderName: String,
    val relativePath: String
)

/** Las carpetas vigiladas y los libros nuevos que hay en ellas. */
class WatchedFolderRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val clock: Clock
) {
    private val dao = database.watchedFolderDao()

    val folders: Flow<List<WatchedFolder>> = dao.observeAll()

    val newFiles: Flow<List<NewFile>> = dao.observeNewFiles()

    suspend fun all(): List<WatchedFolder> = dao.all()

    suspend fun add(treeUri: String, name: String): Long = dao.insert(
        WatchedFolderEntity(treeUri = treeUri, displayName = name, addedAt = clock.now())
    )

    /** Cambia la dirección de una carpeta que se quedó sin acceso. */
    suspend fun chooseAgain(folderId: Long, treeUri: String, name: String) =
        dao.chooseAgain(folderId, treeUri, name)

    /** Deja de vigilarla. Sus libros quedan como no encontrados y conservan su progreso. */
    suspend fun remove(folderId: Long) = database.withTransaction {
        markFilesMissing(folderId)
        dao.delete(folderId)
    }

    /** La carpeta no se puede leer. Sus libros quedan como no encontrados. */
    suspend fun markWithoutAccess(folderId: Long) = database.withTransaction {
        markFilesMissing(folderId)
        dao.markWithoutAccess(folderId)
    }

    /** La carpeta se revisó entera, así que también tiene acceso. */
    suspend fun markScanned(folderId: Long) = dao.markScanned(folderId, clock.now())

    private suspend fun markFilesMissing(folderId: Long) {
        val fileIds = database.bookFileDao().presentIn(folderId).map { it.id }
        database.bookFileDao().markMissing(fileIds, clock.now())
    }
}
