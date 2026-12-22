package app.raccoontail.folders

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import app.raccoontail.data.folders.FoundFile
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

private const val EPUB_EXTENSION = ".epub"
private const val EPUB_MEDIA_TYPE = "application/epub+zip"

/** Lo que hay en una carpeta vigilada. */
internal sealed interface FolderListing {
    /** @property complete `false` si alguna subcarpeta no se pudo leer. */
    data class Listed(val files: List<FoundFile>, val complete: Boolean) : FolderListing

    /** La carpeta se borró, su tarjeta no está o Android retiró el permiso. */
    data object NoAccess : FolderListing
}

/** Busca los EPUB de una carpeta y sus subcarpetas. Solo lee. */
internal class FolderReader @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    /** Nombre visible de la carpeta, o `null` si no se puede leer. */
    suspend fun name(treeUri: String): String? = withContext(Dispatchers.IO) {
        val tree = treeUri.toUri()
        val folder =
            DocumentsContract.buildDocumentUriUsingTree(
                tree,
                DocumentsContract.getTreeDocumentId(tree)
            )
        query(folder)?.firstOrNull()?.name
    }

    suspend fun list(treeUri: String): FolderListing = withContext(Dispatchers.IO) {
        if (name(treeUri) == null) return@withContext FolderListing.NoAccess

        val tree = treeUri.toUri()
        val files = mutableListOf<FoundFile>()
        var complete = true
        // Carpetas por leer: su identificador y su ruta dentro de la carpeta vigilada.
        val pending = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(tree) to ""))
        while (pending.isNotEmpty()) {
            ensureActive()
            val (folderId, folderPath) = pending.removeFirst()
            val children =
                query(DocumentsContract.buildChildDocumentsUriUsingTree(tree, folderId))
            if (children == null) {
                complete = false
                continue
            }
            for (child in children) {
                // Con punto empiezan los archivos ocultos y los de la papelera de Android.
                if (child.name.startsWith('.')) continue
                val path = folderPath + child.name
                when {
                    child.isFolder -> pending += child.id to "$path/"
                    child.isEpub -> files += child.toFoundFile(tree, path)
                }
            }
        }
        FolderListing.Listed(files, complete)
    }

    /** Pregunta a la app de archivos. Devuelve `null` si falla o si aún está cargando. */
    private fun query(uri: Uri): List<Entry>? = try {
        context.contentResolver.query(uri, COLUMNS, null, null)?.use { cursor ->
            val loading = cursor.extras.getBoolean(DocumentsContract.EXTRA_LOADING)
            if (loading) null else cursor.readEntries()
        }
    } catch (_: RuntimeException) {
        // Cada app de archivos falla a su manera; sin permiso es una SecurityException.
        null
    }

    private fun Cursor.readEntries(): List<Entry> = buildList {
        // Las columnas llegan en el orden de COLUMNS.
        while (moveToNext()) {
            add(
                Entry(
                    id = getString(0),
                    name = getString(1).orEmpty(),
                    mediaType = getString(2),
                    sizeBytes = getLong(3),
                    modifiedAt = Instant.fromEpochMilliseconds(getLong(4))
                )
            )
        }
    }

    /** Un archivo o una carpeta, tal como lo describe Android. */
    private class Entry(
        val id: String,
        val name: String,
        val mediaType: String?,
        val sizeBytes: Long,
        val modifiedAt: Instant
    ) {
        val isFolder get() = mediaType == Document.MIME_TYPE_DIR
        val isEpub
            get() =
                mediaType == EPUB_MEDIA_TYPE || name.endsWith(EPUB_EXTENSION, ignoreCase = true)

        fun toFoundFile(tree: Uri, path: String) = FoundFile(
            uri = DocumentsContract.buildDocumentUriUsingTree(tree, id).toString(),
            name = name,
            relativePath = path,
            sizeBytes = sizeBytes,
            modifiedAt = modifiedAt
        )
    }

    private companion object {
        val COLUMNS =
            arrayOf(
                Document.COLUMN_DOCUMENT_ID,
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_MIME_TYPE,
                Document.COLUMN_SIZE,
                Document.COLUMN_LAST_MODIFIED
            )
    }
}
