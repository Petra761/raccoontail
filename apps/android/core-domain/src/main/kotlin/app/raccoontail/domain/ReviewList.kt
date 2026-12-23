package app.raccoontail.domain

import kotlin.time.Instant

/** Por qué no se puede abrir un libro en revisión. */
enum class UnreadableReason {
    /** Tiene protección anticopia. */
    DRM,
    DAMAGED
}

/** En qué punto está la consulta de un libro a los catálogos en línea. */
enum class LookupState {
    /** Espera a tener internet o se está consultando. */
    WAITING,

    /** Ya se consultó, o no hace falta. */
    DONE,

    /** Los catálogos fallaron varias veces y se dejó de intentar. */
    FAILED
}

/**
 * Un libro que espera la aprobación del usuario, con lo que la app propone para él.
 *
 * @property secondTitle otro nombre de la obra, para reconocerla.
 * @property catalogEntryId la obra del catálogo que se propone, o `null` si no se sabe.
 * @property catalogSource el catálogo de esa obra.
 * @property optionCount cuántas obras del catálogo pueden ser este libro.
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
    val unreadableReason: UnreadableReason? = null,
    val secondTitle: String? = null,
    val catalogEntryId: Long? = null,
    val catalogSource: CatalogSource? = null,
    val lookup: LookupState = LookupState.DONE,
    val optionCount: Int = 0
) {
    /** El catálogo encontró obras parecidas y el usuario no ha elegido ninguna. */
    val needsChoice: Boolean get() = optionCount > 0 && catalogEntryId == null
}

/**
 * Una serie que ya está en el estante.
 *
 * @property otherTitles los demás títulos por los que se la conoce.
 * @property volumes en orden de lectura.
 * @property secondTitle otro nombre de la serie, para reconocerla.
 * @property catalogEntryId la obra del catálogo que es, o `null` si no se ha identificado.
 * @property catalogSource el catálogo de esa obra.
 */
data class ShelfSeries(
    val id: Long,
    val title: String,
    val otherTitles: List<String>,
    val volumes: List<ShelfVolume>,
    val kind: SeriesKind,
    val secondTitle: String? = null,
    val catalogEntryId: Long? = null,
    val catalogSource: CatalogSource? = null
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
        /** Los que se pueden aprobar, aunque falte consultar el catálogo. */
        val approvable: List<PendingBook>
            get() = books.filter { it.isDecided }.distinctBy { it.volumeNumber }

        /** Los que se pueden aprobar sin mirar nada más. */
        val ready: List<PendingBook>
            get() = approvable.filter { it.lookup != LookupState.WAITING }

        /** Hay otro archivo antes con el mismo tomo: se decide cuando ese se apruebe. */
        fun isRepeated(book: PendingBook): Boolean = book.isDecided && book !in approvable

        private val PendingBook.isDecided get() = !needsCheck && !needsChoice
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

    /**
     * El catálogo encontró qué puede ser una serie que ya está en el estante.
     *
     * @property entryId la obra encontrada, igual que [workTitle]. Son `null` si hay varias
     *   parecidas y hay que elegir: [optionCount] dice cuántas.
     */
    data class Suggestion(
        val seriesId: Long,
        val seriesTitle: String,
        val workTitle: String?,
        val entryId: Long?,
        val optionCount: Int = 0
    ) : ReviewEntry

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
fun reviewList(
    pending: List<PendingBook>,
    shelf: List<ShelfSeries>,
    suggestions: List<ReviewEntry.Suggestion> = emptyList()
): List<ReviewEntry> {
    val (unreadable, openable) = pending.partition { it.unreadableReason != null }
    val (copies, books) = openable.partition { it.copyOf != null }
    val seriesByTitle = SeriesByTitle(shelf)

    val sameVolume = mutableListOf<ReviewEntry.SameVolume>()
    val bySeries = LinkedHashMap<Any, MutableList<PendingBook>>()
    for (book in books) {
        val series = seriesByTitle.find(
            book.title,
            book.kind,
            book.catalogEntryId,
            book.catalogSource
        )
        val volume = series?.volumes?.find { it.number == book.volumeNumber }
        val current = volume?.fileToCompare(book.language)
        if (current != null && !book.needsCheck && !book.needsChoice) {
            sameVolume += ReviewEntry.SameVolume(book, series.title, volume.id, current)
        } else {
            bySeries.getOrPut(series ?: book.workKey) { mutableListOf() } += book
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
        suggestions +
        copies.map { ReviewEntry.ExactCopy(it, it.copyOf.orEmpty()) } +
        unreadable.map { ReviewEntry.Unreadable(it, checkNotNull(it.unreadableReason)) }
}

/** Los libros con la misma clave son de la misma obra. */
private val PendingBook.workKey: Any
    get() = catalogEntryId ?: ((kind == SeriesKind.MANGA) to titleKey(title))

/** Encuentra una serie por cualquiera de sus títulos. El principal manda sobre los demás. */
class SeriesByTitle(private val series: List<ShelfSeries>) {
    private val byMainTitle = series.groupBy { titleKey(it.title) }
    private val byOtherTitle =
        series
            .flatMap { one -> one.otherTitles.map { titleKey(it) to one } }
            .groupBy({ it.first }, { it.second })

    /**
     * La serie de un libro que se llama [title], o `null` si no está en el estante. La novela
     * y el manga de una obra pueden llamarse igual, así que el título solo no basta.
     */
    fun find(
        title: String,
        kind: SeriesKind,
        catalogEntryId: Long? = null,
        catalogSource: CatalogSource? = null
    ): ShelfSeries? {
        if (catalogEntryId != null) {
            series.find { it.catalogEntryId == catalogEntryId }?.let { return it }
        }
        val key = titleKey(title)
        val sameTitle =
            (byMainTitle[key].orEmpty() + byOtherTitle[key].orEmpty())
                // En un mismo catálogo, dos obras son distintas aunque se llamen igual. En dos
                // catálogos no se sabe, y decide el título.
                .filter {
                    catalogEntryId == null ||
                        it.catalogEntryId == null ||
                        it.catalogSource != catalogSource
                }
        return sameTitle.find { it.kind == kind }
            // La app puede confundir una novela ligera con otro libro, pero no con un manga.
            ?: sameTitle.find { it.kind != SeriesKind.MANGA && kind != SeriesKind.MANGA }
    }
}

/**
 * La serie que ya es [work], guardada como [entryId], o `null` si no hay ninguna. También vale
 * la que se identificó como esa obra con otro catálogo.
 */
fun List<ShelfSeries>.findWork(entryId: Long, work: CatalogWork): ShelfSeries? =
    find { it.catalogEntryId == entryId }
        ?: find { series ->
            series.catalogEntryId != null &&
                series.catalogSource != work.source &&
                series.kind == work.kind &&
                (series.otherTitles + series.title).any { titleKey(it) == titleKey(work.mainTitle) }
        }

/** El archivo en el mismo idioma o, si no hay, el que se está leyendo. */
private fun ShelfVolume.fileToCompare(language: String?): ShelfFile? =
    files.find { sameLanguage(it.language, language) }
        ?: files.maxWithOrNull(compareBy(nullsFirst()) { it.lastReadAt })

/** "es" y "es-MX" son el mismo idioma. Si falta uno, no se sabe. */
private fun sameLanguage(one: String?, other: String?): Boolean =
    one != null && other != null && one.mainLanguage().equals(other.mainLanguage(), true)

private fun String.mainLanguage() = substringBefore('-').substringBefore('_')
