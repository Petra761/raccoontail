package app.raccoontail.identify

import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.titleKey
import app.raccoontail.ui.formatVolume
import app.raccoontail.ui.isValidVolume
import app.raccoontail.ui.parseVolume
import java.util.Locale

/**
 * Lo que se decide al identificar un libro o una serie.
 *
 * @property titles los nombres entre los que se elige. Los más útiles van primero.
 * @property title el elegido.
 * @property volumes el tomo escrito para cada archivo. Vacío si no tiene.
 */
data class IdentifyForm(
    val titles: List<String>,
    val title: String,
    val volumes: Map<Long, String>,
    val cover: CoverChoice
) {
    val canSave: Boolean get() = volumes.values.all(::isValidVolume)

    val volumeNumbers: Map<Long, Double?> get() = volumes.mapValues { parseVolume(it.value) }

    fun withVolume(fileId: Long, volume: String) = copy(volumes = volumes + (fileId to volume))
}

/**
 * El formulario para identificar [books] como [work]. Con una serie del estante, [books] está
 * vacía.
 *
 * @param currentTitle cómo se llama ahora: puede ser el nombre que el usuario conoce.
 * @param keepTitle ya era esa obra, así que el nombre actual lo eligió el usuario.
 */
fun identifyForm(
    work: CatalogWork,
    currentTitle: String,
    books: List<PendingBook>,
    locale: Locale,
    hasFileCover: Boolean = false,
    keepTitle: Boolean = false
): IdentifyForm {
    val titles =
        (
            listOfNotNull(work.mainTitle, work.secondTitle, currentTitle) + work.titles.map {
                it.text
            }
            )
            .distinctBy(::titleKey)
    val title = if (keepTitle) currentTitle else work.mainTitle
    return IdentifyForm(
        titles = titles,
        // De dos que se escriben casi igual solo queda uno.
        title = titles.first { titleKey(it) == titleKey(title) },
        volumes =
            books.associate { book ->
                book.fileId to book.volumeNumber?.let { formatVolume(it, locale) }.orEmpty()
            },
        cover = if (hasFileCover) CoverChoice.FILE else CoverChoice.CATALOG
    )
}
