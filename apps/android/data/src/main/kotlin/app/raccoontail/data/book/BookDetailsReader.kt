package app.raccoontail.data.book

import android.graphics.Bitmap
import android.util.Size
import androidx.core.net.toUri
import app.raccoontail.domain.UnreadableReason
import java.io.IOException
import javax.inject.Inject
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.coverFitting

/**
 * Los datos que trae un libro por dentro, tal como están escritos. Lo que falta es `null`.
 *
 * @property subjects géneros y tipo de obra, por ejemplo "Novela Ligera".
 */
data class BookDetails(
    val title: String? = null,
    val author: String? = null,
    val series: String? = null,
    val volumeNumber: Double? = null,
    val language: String? = null,
    val subjects: List<String> = emptyList(),
    val cover: Bitmap? = null
)

sealed interface BookDetailsResult {
    data class Read(val details: BookDetails) : BookDetailsResult

    /** El archivo se leyó, pero no se puede abrir como libro. */
    data class Unreadable(val reason: UnreadableReason) : BookDetailsResult

    /** Ahora no se puede leer: se movió, se borró o la nube no responde. */
    data object TryLater : BookDetailsResult
}

/** Tamaño máximo de las portadas: de sobra para verlas en el estante sin ocupar mucho. */
private val COVER_SIZE = Size(600, 900)

/** Donde Readium deja el tipo de obra (`dc:type`). */
private const val TYPE = "http://purl.org/dc/terms/type"

/** Lee los datos y la portada de un EPUB. */
class BookDetailsReader @Inject constructor(private val opener: BookOpener) {
    suspend fun read(uri: String): BookDetailsResult = try {
        when (val result = opener.openWithoutPages(uri.toUri())) {
            is OpenBookResult.Opened ->
                try {
                    BookDetailsResult.Read(result.publication.details())
                } finally {
                    result.publication.close()
                }

            is OpenBookResult.Failed -> result.error.toDetailsResult()
        }
    } catch (_: IOException) {
        BookDetailsResult.TryLater
    } catch (_: SecurityException) {
        BookDetailsResult.TryLater
    }

    private suspend fun Publication.details(): BookDetails {
        // Muchos EPUB de fans marcan la serie como "conjunto" y no como "serie".
        val series = (metadata.belongsToSeries + metadata.belongsToCollections).firstOrNull()
        return BookDetails(
            title = metadata.title,
            // Solo el primero: Readium añade a quien ilustra como si fuera otro autor.
            author = metadata.authors.firstOrNull()?.name,
            series = series?.name,
            volumeNumber = series?.position,
            language = metadata.languages.firstOrNull(),
            subjects =
                metadata.subjects.map { it.name } + listOfNotNull(metadata[TYPE] as? String),
            cover = coverFitting(COVER_SIZE)
        )
    }

    private fun OpenBookError.toDetailsResult(): BookDetailsResult = when (this) {
        OpenBookError.UNREADABLE -> BookDetailsResult.TryLater
        OpenBookError.UNSUPPORTED -> BookDetailsResult.Unreadable(UnreadableReason.DAMAGED)
        OpenBookError.PROTECTED -> BookDetailsResult.Unreadable(UnreadableReason.DRM)
    }
}
