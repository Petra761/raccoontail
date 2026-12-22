package app.raccoontail.data.book

import androidx.room.withTransaction
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.PreviousAddressEntity
import app.raccoontail.data.database.RaccoonTailDatabase
import javax.inject.Inject

/**
 * Encuentra el libro que se va a abrir. Un mismo libro puede llegar con varias direcciones:
 * la de "Abrir EPUB", la de su carpeta o la que tenía antes de moverse. La huella dice si es
 * uno que ya se estaba leyendo.
 */
class BookFinder @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val fingerprinter: FileFingerprinter
) {
    private val files = database.bookFileDao()
    private val previousAddresses = database.previousAddressDao()

    /**
     * Devuelve la dirección desde la que se puede leer [bookUri]: la misma o, si ahí ya no
     * está, otra donde siga el libro.
     *
     * Hay que llamarla antes de leer la posición guardada: así, un libro conocido que llega
     * con una dirección nueva se abre en su página.
     */
    suspend fun find(bookUri: String): String {
        val fingerprint = fingerprinter.fingerprint(bookUri)
        if (fingerprint != null) {
            recognize(bookUri, fingerprint)
            return bookUri
        }
        val file = files.byUri(bookUri) ?: return bookUri
        val otherAddresses = listOf(file.documentUri) + previousAddresses.ofFile(file.id)
        return otherAddresses.find { it != bookUri && hasBook(it, file) } ?: bookUri
    }

    /** `true` si las dos direcciones llevan al mismo libro. */
    suspend fun isSameBook(uri: String, otherUri: String): Boolean {
        if (uri == otherUri) return true
        val file = files.byUri(uri) ?: return false
        return file.id == files.byUri(otherUri)?.id
    }

    /** Comprueba que [file] sigue en [uri], y no otro libro que ocupó su sitio. */
    private suspend fun hasBook(uri: String, file: BookFileEntity): Boolean {
        val fingerprint = fingerprinter.fingerprint(uri) ?: return false
        // En su dirección actual pudo cambiar de contenido: sigue siendo el mismo libro.
        if (uri != file.documentUri && fingerprint != file.fingerprint) return false
        recognize(uri, fingerprint)
        return true
    }

    /** Si el libro de [uri] ya se conocía por otra dirección, las relaciona. */
    private suspend fun recognize(uri: String, fingerprint: String) {
        database.withTransaction {
            if (files.atUri(uri) != null) return@withTransaction
            val known = files.withFingerprint(fingerprint)
            when {
                // Es un libro nuevo. Si otro estuvo antes en esta dirección, ya no cuenta.
                known == null -> previousAddresses.delete(uri)

                known.isInFolder -> files.savePreviousAddress(PreviousAddressEntity(uri, known.id))

                // Se había perdido, o era suelto: ahora está aquí.
                else ->
                    files.move(
                        known.copy(
                            folderId = null,
                            presence = FilePresence.PRESENT,
                            missingSince = null
                        ),
                        newUri = uri
                    )
            }
        }
    }

    private val BookFileEntity.isInFolder: Boolean
        get() = folderId != null && presence == FilePresence.PRESENT
}
