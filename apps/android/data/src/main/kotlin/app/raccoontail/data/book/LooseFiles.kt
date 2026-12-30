package app.raccoontail.data.book

import android.content.Context
import android.database.Cursor
import android.net.Uri
import android.provider.DocumentsContract.Document
import androidx.core.net.toUri
import androidx.room.withTransaction
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.domain.BookFormat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Registra en la colección los libros que se abren sueltos, uno por uno. No tienen
 * carpeta vigilada: la pondrá la revisión de carpetas si los encuentra.
 */
class LooseFiles @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val database: RaccoonTailDatabase,
    private val fingerprinter: FileFingerprinter,
    private val clock: Clock
) {
    private val dao = database.bookFileDao()

    /**
     * El archivo [bookUri]. Si es la primera vez que se ve, lo registra solo con su
     * dirección, sin preguntar nada a Android: ver [updateDetails].
     */
    suspend fun findOrAdd(bookUri: String): BookFileEntity = database.withTransaction {
        dao.byUri(bookUri) ?: newFile(bookUri).let { it.copy(id = dao.insert(it)) }
    }

    /**
     * Completa el nombre, el tamaño y la fecha del archivo con lo que diga Android, y
     * calcula su huella: así se le reconoce si se mueve a una carpeta. Va aparte porque
     * responde la app que guarda el archivo, y puede tardar: una nube, por ejemplo. Lo que
     * no conteste se queda como estaba.
     */
    suspend fun updateDetails(bookUri: String) {
        val details = withContext(Dispatchers.IO) { queryDetails(bookUri.toUri()) }
        dao.updateLooseDetails(
            documentUri = bookUri,
            name = details?.name,
            sizeBytes = details?.sizeBytes,
            modifiedAt = details?.modifiedAt,
            fingerprint = fingerprinter.fingerprint(bookUri)
        )
    }

    /** Cómo se llama el archivo [bookUri], para mostrarlo. */
    suspend fun nameOf(bookUri: String): String =
        withContext(Dispatchers.IO) { queryDetails(bookUri.toUri()) }?.name ?: nameIn(bookUri)

    private fun nameIn(bookUri: String) =
        bookUri.toUri().lastPathSegment?.substringAfterLast('/') ?: bookUri

    private fun newFile(bookUri: String): BookFileEntity {
        val name = nameIn(bookUri)
        return BookFileEntity(
            documentUri = bookUri,
            relativePath = name,
            fileName = name,
            // Es el único formato que la app abre por ahora.
            format = BookFormat.EPUB,
            sizeBytes = 0,
            lastModifiedAt = Instant.fromEpochMilliseconds(0),
            addedAt = clock.now()
        )
    }

    /** Lo que Android sabe del archivo, o `null` si se borró o ya no hay permiso. */
    private fun queryDetails(uri: Uri): FileDetails? = try {
        context.contentResolver.query(uri, FILE_COLUMNS, null, null, null)?.use { cursor ->
            if (cursor.moveToFirst()) cursor.toFileDetails() else null
        }
    } catch (_: RuntimeException) {
        // Cada app de archivos falla a su manera. Sin estos datos, la posición del
        // libro se guarda igual.
        null
    }

    private fun Cursor.toFileDetails() = FileDetails(
        name = valueOf(Document.COLUMN_DISPLAY_NAME, Cursor::getString),
        sizeBytes = valueOf(Document.COLUMN_SIZE, Cursor::getLong),
        modifiedAt =
            valueOf(Document.COLUMN_LAST_MODIFIED, Cursor::getLong)
                ?.let(Instant::fromEpochMilliseconds)
    )

    /** Valor de [column], o `null` si la app de archivos no lo da. */
    private fun <T> Cursor.valueOf(column: String, read: Cursor.(Int) -> T): T? {
        val index = getColumnIndex(column)
        return if (index == -1 || isNull(index)) null else read(index)
    }

    private class FileDetails(val name: String?, val sizeBytes: Long?, val modifiedAt: Instant?)

    private companion object {
        val FILE_COLUMNS =
            arrayOf(
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_SIZE,
                Document.COLUMN_LAST_MODIFIED
            )
    }
}
