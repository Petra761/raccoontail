package app.raccoontail.domain

import kotlin.time.Instant

/** Por qué no se puede abrir un libro en revisión. */
enum class UnreadableReason {
    /** Tiene protección anticopia. */
    DRM,
    DAMAGED
}

/**
 * Un libro que espera la aprobación del usuario, con lo que la app propone para él.
 *
 * @property needsCheck la propuesta no es segura: no se aprueba junto con las demás.
 * @property copyOf nombre del archivo del que es copia exacta, o `null` si no lo es.
 * @property unreadableReason por qué no se puede abrir, o `null` si se abre bien.
 */
data class PendingBook(
    val fileId: Long,
    val uri: String,
    val fileName: String,
    val title: String,
    val volumeNumber: Double?,
    val kind: SeriesKind,
    val author: String? = null,
    val language: String? = null,
    val coverPath: String? = null,
    val needsCheck: Boolean = false,
    val copyOf: String? = null,
    val unreadableReason: UnreadableReason? = null
)

/**
 * Una serie que ya está en el estante.
 *
 * @property otherTitles los demás títulos por los que se la conoce.
 * @property volumes en orden de lectura.
 */
data class ShelfSeries(
    val id: Long,
    val title: String,
    val otherTitles: List<String>,
    val volumes: List<ShelfVolume>
)

data class ShelfVolume(
    val id: Long,
    val number: Double?,
    val files: List<ShelfFile>,
    val coverPath: String? = null
)

/**
 * Uno de los archivos de un tomo.
 *
 * @property isMissing ya no está en su carpeta, pero conserva su progreso.
 * @property progression parte leída, de 0 a 1, o `null` si nunca se abrió.
 */
data class ShelfFile(
    val fileId: Long,
    val uri: String,
    val fileName: String,
    val language: String?,
    val isMissing: Boolean,
    val progression: Double?,
    val lastReadAt: Instant?,
    val bookmarkCount: Int
)

/** Cada tarjeta de la lista de revisión. */
sealed interface ReviewEntry {
    /** Libros de una misma serie. [seriesId] es `null` si todavía no está en el estante. */
    data class SeriesGroup(val title: String, val seriesId: Long?, val books: List<PendingBook>) :
        ReviewEntry {
        /** Los que se pueden aprobar sin mirar nada más. */
        val ready: List<PendingBook>
            get() = books.filter { !it.needsCheck }.distinctBy { it.volumeNumber }

        /** Hay otro archivo antes con el mismo tomo: se decide cuando ese se apruebe. */
        fun isRepeated(book: PendingBook): Boolean = !book.needsCheck && book !in ready
    }

    /**
     * Otro archivo de un tomo que ya está en el estante.
     *
     * @property current el archivo del tomo que se reemplazaría.
     */
    data class SameVolume(
        val book: PendingBook,
        val seriesTitle: String,
        val volumeId: Long,
        val current: ShelfFile
    ) : ReviewEntry {
        /** Lo más probable es que [book] sea una versión mejor, y no otro idioma. */
        val isSameLanguage: Boolean get() = sameLanguage(book.language, current.language)
    }

    data class ExactCopy(val book: PendingBook, val originalName: String) : ReviewEntry

    data class Unreadable(val book: PendingBook, val reason: UnreadableReason) : ReviewEntry
}

/** Todo lo que aprueba "Aprobar los listos". */
val List<ReviewEntry>.readyBooks: List<PendingBook>
    get() = filterIsInstance<ReviewEntry.SeriesGroup>().flatMap { it.ready }

/**
 * Ordena los libros pendientes en tarjetas. Se calcula cada vez que cambia algo: al aprobar
 * o corregir un libro, los demás encuentran su sitio solos.
 */
fun reviewList(pending: List<PendingBook>, shelf: List<ShelfSeries>): List<ReviewEntry> {
    val (unreadable, openable) = pending.partition { it.unreadableReason != null }
    val (copies, books) = openable.partition { it.copyOf != null }
    val seriesByTitle = SeriesByTitle(shelf)

    val sameVolume = mutableListOf<ReviewEntry.SameVolume>()
    val bySeries = LinkedHashMap<Any, MutableList<PendingBook>>()
    for (book in books) {
        val series = seriesByTitle[book.title]
        val volume = series?.volumes?.find { it.number == book.volumeNumber }
        val current = volume?.fileToCompare(book.language)
        if (current != null && !book.needsCheck) {
            sameVolume += ReviewEntry.SameVolume(book, series.title, volume.id, current)
        } else {
            bySeries.getOrPut(series ?: titleKey(book.title)) { mutableListOf() } += book
        }
    }
    val groups =
        bySeries.map { (series, group) ->
            val known = series as? ShelfSeries
            val ordered = group.sortedWith(compareBy(nullsLast()) { it.volumeNumber })
            ReviewEntry.SeriesGroup(
                title = known?.title ?: ordered.first().title,
                seriesId = known?.id,
                books = ordered
            )
        }

    return groups.sortedBy { titleKey(it.title) } +
        sameVolume +
        copies.map { ReviewEntry.ExactCopy(it, it.copyOf.orEmpty()) } +
        unreadable.map { ReviewEntry.Unreadable(it, checkNotNull(it.unreadableReason)) }
}

/** Encuentra una serie por cualquiera de sus títulos. El principal manda sobre los demás. */
class SeriesByTitle(series: List<ShelfSeries>) {
    private val byKey =
        buildMap {
            for (one in series) putIfAbsent(titleKey(one.title), one)
            for (one in series) one.otherTitles.forEach { putIfAbsent(titleKey(it), one) }
        }

    operator fun get(title: String): ShelfSeries? = byKey[titleKey(title)]
}

/** El archivo en el mismo idioma o, si no hay, el que se está leyendo. */
private fun ShelfVolume.fileToCompare(language: String?): ShelfFile? =
    files.find { sameLanguage(it.language, language) }
        ?: files.maxWithOrNull(compareBy(nullsFirst()) { it.lastReadAt })

/** "es" y "es-MX" son el mismo idioma. Si falta uno, no se sabe. */
private fun sameLanguage(one: String?, other: String?): Boolean =
    one != null && other != null && one.mainLanguage().equals(other.mainLanguage(), true)

private fun String.mainLanguage() = substringBefore('-').substringBefore('_')
