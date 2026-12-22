package app.raccoontail.voice

import android.graphics.Bitmap
import android.util.Size
import androidx.media3.common.MediaMetadata
import app.raccoontail.data.book.currentEntryIndex
import app.raccoontail.data.book.tableOfContentsEntries
import java.io.ByteArrayOutputStream
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref
import org.readium.r2.shared.publication.services.coverFitting
import org.readium.r2.shared.util.Url

// La portada viaja a otros procesos de Android, que limitan el tamaño.
private val COVER_SIZE = Size(400, 400)

/** Datos del libro que se ven en la notificación. */
internal class BookInfo private constructor(
    private val publication: Publication,
    private val cover: ByteArray?
) {
    private val toc = publication.tableOfContentsEntries()
    private val title = publication.metadata.title.orEmpty()

    /** Capítulo al que pertenece [href], título del libro y portada. */
    fun metadataAt(href: Url): MediaMetadata {
        val chapter =
            currentEntryIndex(toc, publication.readingOrder.indexOfFirstWithHref(href))
                ?.let { index -> toc[index].title }
        return MediaMetadata
            .Builder()
            .setTitle(chapter ?: title)
            .setArtist(title.takeIf { chapter != null })
            .apply {
                if (cover != null) setArtworkData(cover, MediaMetadata.PICTURE_TYPE_FRONT_COVER)
            }.build()
    }

    companion object {
        suspend fun of(publication: Publication): BookInfo {
            val cover =
                publication.coverFitting(COVER_SIZE)?.let { bitmap ->
                    ByteArrayOutputStream()
                        .also { bitmap.compress(Bitmap.CompressFormat.JPEG, 85, it) }
                        .toByteArray()
                }
            return BookInfo(publication, cover)
        }
    }
}
