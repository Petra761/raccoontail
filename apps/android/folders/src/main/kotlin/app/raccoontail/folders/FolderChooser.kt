package app.raccoontail.folders

import android.content.Context
import android.content.Intent
import androidx.core.net.toUri
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.folders.WatchedFolderRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/** Qué pasó al elegir una carpeta. */
sealed interface AddFolderResult {
    data object Added : AddFolderResult

    /** Ya se vigila, sola o dentro de [folderName]. */
    data class AlreadyIncluded(val folderName: String) : AddFolderResult

    /** Android no deja leerla. */
    data object NoPermission : AddFolderResult
}

/**
 * Agrega y quita carpetas vigiladas, con su permiso de lectura. Nunca vigila una carpeta que
 * está dentro de otra: sus libros aparecerían dos veces.
 */
class FolderChooser @Inject internal constructor(
    @param:ApplicationContext private val context: Context,
    private val folders: WatchedFolderRepository,
    private val reader: FolderReader,
    private val scans: FolderScans
) {
    /** Agrega la carpeta [treeUri], la dirección que da el selector de Android. */
    suspend fun add(treeUri: String): AddFolderResult = choose(treeUri, replacing = null)

    /** Pone [treeUri] en lugar de una carpeta que se quedó sin acceso. */
    suspend fun chooseAgain(folderId: Long, treeUri: String): AddFolderResult =
        choose(treeUri, replacing = folders.all().find { it.id == folderId })

    /** Deja de vigilar [folder]. No toca sus archivos. */
    suspend fun remove(folder: WatchedFolder) = withContext(NonCancellable) {
        folders.remove(folder.id)
        releasePermission(folder.treeUri)
    }

    // NonCancellable: termina aunque se salga de la pantalla, para no dejar una carpeta
    // guardada sin permiso ni un permiso sin carpeta.
    private suspend fun choose(treeUri: String, replacing: WatchedFolder?) =
        withContext(NonCancellable) {
            val watched = folders.all()
            val name = if (takePermission(treeUri)) reader.name(treeUri) else null
            if (name == null) {
                if (watched.none { it.treeUri == treeUri }) releasePermission(treeUri)
                return@withContext AddFolderResult.NoPermission
            }

            val container =
                watched.find { it.hasAccess && it != replacing && contains(it.treeUri, treeUri) }
            if (container != null) {
                if (container.treeUri != treeUri) releasePermission(treeUri)
                return@withContext AddFolderResult.AlreadyIncluded(container.name)
            }

            // La misma carpeta puede estar guardada desde antes, sin acceso.
            val previous = watched.find { it.treeUri == treeUri } ?: replacing
            if (previous == null) {
                folders.add(treeUri, name)
            } else {
                folders.chooseAgain(previous.id, treeUri, name)
                if (previous.treeUri != treeUri) releasePermission(previous.treeUri)
            }
            // Las que quedan dentro de la nueva sobran. La revisión reconoce sus libros.
            watched
                .filter { it.id != previous?.id && contains(treeUri, it.treeUri) }
                .forEach { remove(it) }
            scans.scanSoon()
            AddFolderResult.Added
        }

    /** Pide que el permiso de lectura dure después de cerrar la app y reiniciar. */
    private fun takePermission(treeUri: String): Boolean = try {
        context.contentResolver.takePersistableUriPermission(
            treeUri.toUri(),
            Intent.FLAG_GRANT_READ_URI_PERMISSION
        )
        true
    } catch (_: SecurityException) {
        false
    }

    private fun releasePermission(treeUri: String) {
        try {
            context.contentResolver.releasePersistableUriPermission(
                treeUri.toUri(),
                Intent.FLAG_GRANT_READ_URI_PERMISSION
            )
        } catch (_: SecurityException) {
            // Android ya lo había retirado.
        }
    }
}
