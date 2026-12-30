package app.raccoontail.identify

import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.findWork
import app.raccoontail.domain.findWorkOrTitle

/**
 * Un libro al que se le puede cambiar el número de tomo mientras se identifica.
 *
 * @property id el archivo en revisión o el tomo del estante.
 */
data class BookToIdentify(val id: Long, val fileName: String, val volumeNumber: Double?)

/**
 * La obra elegida y lo que se identifica con ella.
 *
 * @property books vacía si se identifica una serie entera.
 * @property currentTitle cómo se llama ahora.
 * @property keepTitle ese nombre lo eligió el usuario para esta obra: se propone el mismo.
 * @property seriesToJoin la otra serie del estante que ya es esta obra. Al guardar se unen o, si
 *   es un solo tomo, pasa a ella.
 * @property fileCover la portada que trae el archivo, si es uno solo en revisión.
 * @property volume el tomo del estante que se identifica, o `null` si es otra cosa.
 */
data class IdentifyDetails(
    val saved: SavedWork,
    val books: List<BookToIdentify>,
    val shelf: List<ShelfSeries>,
    val currentTitle: String,
    val keepTitle: Boolean,
    val seriesToJoin: ShelfSeries? = null,
    val fileCover: String? = null,
    val volume: ShelfVolume? = null
) {
    /** Un archivo en revisión, y no varios ni algo del estante. */
    val isSingleFile: Boolean get() = books.size == 1 && volume == null

    /** De [numbers], los que ya tiene la serie en la que va a quedar si se llama [title]. */
    fun ownedVolumes(title: String, numbers: Collection<Double?>): List<Double> {
        val others =
            shelf.findWorkOrTitle(saved.id, saved.work, title)?.volumes.orEmpty() -
                setOfNotNull(volume)
        return numbers.filterNotNull().distinct().filter { number ->
            others.any { it.number == number }
        }
    }
}

/** Para identificar archivos que están en revisión. */
fun fileDetails(
    saved: SavedWork,
    books: List<PendingBook>,
    shelf: List<ShelfSeries>,
    fileCover: String?
) = IdentifyDetails(
    saved = saved,
    books = books.map { BookToIdentify(it.fileId, it.fileName, it.volumeNumber) },
    shelf = shelf,
    currentTitle = books.first().title,
    keepTitle = books.first().catalogEntryId == saved.id,
    fileCover = fileCover
)

/** Para identificar una serie entera del estante. */
fun seriesDetails(saved: SavedWork, series: ShelfSeries, shelf: List<ShelfSeries>) =
    IdentifyDetails(
        saved = saved,
        books = emptyList(),
        shelf = shelf,
        currentTitle = series.title,
        keepTitle = series.catalogEntryId == saved.id,
        seriesToJoin = (shelf - series).findWork(saved.id, saved.work)
    )

/** Para identificar solo [volume], que ahora está en [series]. */
fun volumeDetails(
    saved: SavedWork,
    series: ShelfSeries,
    volume: ShelfVolume,
    shelf: List<ShelfSeries>
): IdentifyDetails {
    val destination = shelf.findWorkOrTitle(saved.id, saved.work, saved.work.mainTitle)
    val fileName =
        volume.files
            .firstOrNull()
            ?.fileName
            .orEmpty()
    return IdentifyDetails(
        saved = saved,
        books = listOf(BookToIdentify(volume.id, fileName, volume.number)),
        shelf = shelf,
        currentTitle = destination?.title ?: series.title,
        keepTitle = destination != null,
        seriesToJoin = destination?.takeIf { it.id != series.id },
        volume = volume
    )
}
