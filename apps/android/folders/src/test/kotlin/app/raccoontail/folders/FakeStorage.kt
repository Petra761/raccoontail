package app.raccoontail.folders

import android.content.pm.ProviderInfo
import android.database.Cursor
import android.database.MatrixCursor
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import android.provider.DocumentsProvider
import java.io.File
import java.io.FileNotFoundException
import org.robolectric.Robolectric

private const val AUTHORITY = "com.android.externalstorage.documents"

/**
 * Almacenamiento del celular de mentira: responde como el de Android, pero con los archivos
 * de [root].
 */
internal class FakeStorage : DocumentsProvider() {
    lateinit var root: File

    /** Rutas que fallan al leerlas, como si Android hubiera retirado el permiso. */
    val forbidden = mutableSetOf<String>()

    /** Diferencia entre el tamaño que se anuncia y el real: un archivo a medio copiar. */
    var missingBytes = 0L

    /** Cuántos archivos se abrieron. */
    var opened = 0

    fun treeUri(path: String): String =
        DocumentsContract.buildTreeDocumentUri(AUTHORITY, "primary:$path").toString()

    fun fileUri(treePath: String, path: String): String =
        DocumentsContract.buildDocumentUriUsingTree(
            DocumentsContract.buildTreeDocumentUri(AUTHORITY, "primary:$treePath"),
            "primary:$path"
        ).toString()

    /** Dirección que da "Abrir EPUB" para el mismo archivo. */
    fun looseUri(path: String): String =
        DocumentsContract.buildDocumentUri(AUTHORITY, "primary:$path").toString()

    fun write(path: String, content: String = path): File = File(root, path).apply {
        checkNotNull(parentFile).mkdirs()
        writeText(content)
    }

    override fun onCreate() = true

    override fun queryRoots(projection: Array<String>?): Cursor = MatrixCursor(emptyArray())

    override fun queryDocument(documentId: String, projection: Array<String>): Cursor =
        MatrixCursor(projection).apply { addFile(existing(documentId), projection) }

    override fun queryChildDocuments(
        parentDocumentId: String,
        projection: Array<String>,
        sortOrder: String?
    ): Cursor = MatrixCursor(projection).apply {
        existing(parentDocumentId).listFiles().orEmpty().sorted().forEach {
            addFile(it, projection)
        }
    }

    override fun openDocument(
        documentId: String,
        mode: String,
        signal: CancellationSignal?
    ): ParcelFileDescriptor {
        check(mode == "r") { "La app solo puede leer" }
        opened++
        return ParcelFileDescriptor.open(existing(documentId), ParcelFileDescriptor.MODE_READ_ONLY)
    }

    override fun isChildDocument(parentDocumentId: String, documentId: String) =
        documentId == parentDocumentId || documentId.startsWith("$parentDocumentId/")

    private fun existing(documentId: String): File {
        val path = documentId.substringAfter(':')
        if (path in forbidden) throw SecurityException("Sin permiso: $path")
        return File(root, path).also { if (!it.exists()) throw FileNotFoundException(path) }
    }

    private fun MatrixCursor.addFile(file: File, projection: Array<String>) {
        val values =
            mapOf<String, Any>(
                Document.COLUMN_DOCUMENT_ID to "primary:" + file.relativeTo(root).path,
                Document.COLUMN_DISPLAY_NAME to file.name,
                Document.COLUMN_MIME_TYPE to
                    if (file.isDirectory) Document.MIME_TYPE_DIR else "application/octet-stream",
                Document.COLUMN_SIZE to file.length() - missingBytes,
                Document.COLUMN_LAST_MODIFIED to file.lastModified()
            )
        addRow(projection.map { values.getValue(it) })
    }

    companion object {
        /** Lo instala en el Android de prueba con los archivos de [root]. */
        fun install(root: File): FakeStorage {
            val info =
                ProviderInfo().apply {
                    authority = AUTHORITY
                    exported = true
                    grantUriPermissions = true
                    readPermission = "android.permission.MANAGE_DOCUMENTS"
                    writePermission = "android.permission.MANAGE_DOCUMENTS"
                }
            return Robolectric
                .buildContentProvider(FakeStorage::class.java)
                .create(info)
                .get()
                .also { it.root = root }
        }
    }
}
