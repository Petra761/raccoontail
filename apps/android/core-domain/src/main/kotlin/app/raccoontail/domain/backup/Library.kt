package app.raccoontail.domain.backup

import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import kotlin.time.Instant
import kotlinx.serialization.Serializable
import kotlinx.serialization.Transient
import kotlinx.serialization.json.JsonObject

// La colección escrita de forma que signifique lo mismo en cualquier aparato: los archivos se
// reconocen por su huella, y las series, por su obra del catálogo o por su título.
//
// localId es la fila de cada cosa en la base de datos de este celular. No se escribe en el
// respaldo, y es null en lo que viene de uno.

/** @property looseFiles los que no están en ningún tomo: ignorados o leídos por su cuenta. */
@Serializable
data class Library(
    val series: List<LibrarySeries> = emptyList(),
    val looseFiles: List<LibraryFile> = emptyList()
) {
    val volumes: List<LibraryVolume> get() = series.flatMap { it.volumes }
}

@Serializable
data class LibrarySeries(
    val kind: SeriesKind,
    val title: String,
    val otherTitles: List<LibraryTitle> = emptyList(),
    val authors: List<String> = emptyList(),
    val isFavorite: Boolean = false,
    val addedAt: Instant,
    val work: CatalogWork? = null,
    val volumes: List<LibraryVolume> = emptyList(),
    @Transient val localId: Long? = null
)

@Serializable
data class LibraryTitle(val text: String, val type: TitleType, val language: String? = null)

/**
 * @property statusChangedAt cuándo cambió [status] por última vez, o `null` si no se sabe.
 * @property lastReadFile huella del último archivo que se leyó de este tomo.
 */
@Serializable
data class LibraryVolume(
    val number: Double? = null,
    val title: String? = null,
    val addedAt: Instant,
    val status: ReadingStatus = ReadingStatus.PENDING,
    val isStatusManual: Boolean = false,
    val statusChangedAt: Instant? = null,
    val lastReadFile: String? = null,
    val cover: LibraryCover? = null,
    val files: List<LibraryFile> = emptyList(),
    @Transient val localId: Long? = null
)

/**
 * @property image nombre de la imagen dentro del respaldo.
 * @property chosenAt cuándo la eligió el usuario; `null` si la puso la app.
 * @property path dónde está la imagen en este celular, o `null` si no vino en el respaldo.
 */
@Serializable
data class LibraryCover(
    val image: String,
    val source: CoverSource,
    val chosenAt: Instant? = null,
    @Transient val path: String? = null
)

/**
 * @property title y los tres siguientes: lo que el archivo dice de sí mismo por dentro.
 * @property ignored por qué no aparece en la revisión, o `null` si no está ignorado.
 */
@Serializable
data class LibraryFile(
    val fingerprint: String,
    val name: String,
    val format: BookFormat,
    val sizeBytes: Long,
    val language: String? = null,
    val title: String? = null,
    val author: String? = null,
    val series: String? = null,
    val volumeNumber: Double? = null,
    val addedAt: Instant,
    val ignored: LibraryIgnored? = null,
    val progress: LibraryProgress? = null,
    val bookmarks: List<LibraryBookmark> = emptyList(),
    @Transient val localId: Long? = null
)

@Serializable
data class LibraryIgnored(val reason: IgnoreReason, val at: Instant)

/**
 * @property position punto del libro, tal como lo escribe Readium.
 * @property returnPosition página a la que lleva "Volver a donde estabas".
 */
@Serializable
data class LibraryProgress(
    val position: JsonObject,
    val returnPosition: JsonObject? = null,
    val progression: Double,
    val activeReadingMs: Long = 0,
    val updatedAt: Instant
)

@Serializable
data class LibraryBookmark(
    val position: JsonObject,
    val label: String? = null,
    val createdAt: Instant
) {
    /** Los dos marcan la misma página, aunque la frase guardada sea otra. */
    fun isSamePlace(other: LibraryBookmark): Boolean = position["href"] == other.position["href"] &&
        position["locations"] == other.position["locations"]
}
