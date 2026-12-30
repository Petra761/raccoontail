package app.raccoontail.data.review

import androidx.core.net.toUri
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.ReadingProgressEntity
import javax.inject.Inject
import org.readium.r2.shared.publication.services.locateProgression

/**
 * Lleva la lectura a otro archivo del mismo libro. Las páginas no coinciden de uno a otro: se
 * sigue en el mismo porcentaje.
 */
class SameProgress @Inject constructor(private val opener: BookOpener) {
    /** El mismo avance que [current], en [file]. Es `null` si el archivo no se abre. */
    suspend fun inFile(
        file: BookFileEntity,
        current: ReadingProgressEntity
    ): ReadingProgressEntity? {
        val opened =
            opener.open(file.documentUri.toUri()) as? OpenBookResult.Opened ?: return null
        val locator =
            try {
                opened.publication.locateProgression(current.progression)
            } finally {
                opened.publication.close()
            } ?: return null
        return current.copy(
            fileId = file.id,
            locatorJson = locator.toJSON().toString(),
            // Era una página del otro archivo.
            returnLocatorJson = null
        )
    }
}
