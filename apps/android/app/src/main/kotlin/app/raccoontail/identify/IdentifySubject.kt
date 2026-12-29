package app.raccoontail.identify

import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.navigation.IdentifyRoute
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/**
 * Uno de los libros que se identifican.
 *
 * @property id el archivo en revisión o el tomo del estante.
 */
data class SubjectCover(val id: Long, val path: String?) {
    constructor(book: PendingBook) : this(book.fileId, book.coverPath)
}

/**
 * Lo que se va a identificar.
 *
 * @property fileNames vacía si es una serie entera del estante.
 */
data class IdentifySubject(
    val title: String,
    val kind: SeriesKind,
    val fileNames: List<String>,
    val covers: List<SubjectCover> = emptyList()
)

/** Los archivos en revisión [books]. `null` si no queda ninguno. */
fun filesSubject(books: List<PendingBook>): IdentifySubject? {
    val first = books.firstOrNull() ?: return null
    return IdentifySubject(
        title = first.title,
        kind = first.kind,
        fileNames = books.map { it.fileName },
        covers = books.map(::SubjectCover)
    )
}

/** La serie o el tomo de [target], si está en este estante. */
fun List<ShelfSeries>.subjectOf(target: IdentifyRoute): IdentifySubject? {
    val isVolume = target.volumeId != null
    val series =
        find { one ->
            if (isVolume) {
                one.volumes.any { it.id == target.volumeId }
            } else {
                one.id ==
                    target.seriesId
            }
        } ?: return null
    val volumes = series.volumes.filter { !isVolume || it.id == target.volumeId }
    return IdentifySubject(
        title = series.title,
        kind = series.kind,
        fileNames =
            if (isVolume) volumes.flatMap { it.files }.map { it.fileName } else emptyList(),
        covers = volumes.map { SubjectCover(it.id, it.coverPath) }
    )
}

/** Los de [fileIds], en ese mismo orden. */
fun List<PendingBook>.inOrderOf(fileIds: List<Long>): List<PendingBook> =
    fileIds.mapNotNull { id -> find { it.fileId == id } }

/** Busca en la base de datos lo que se va a identificar. */
class IdentifySubjects @Inject constructor(
    private val review: ReviewRepository,
    private val series: SeriesRepository
) {
    /** `null` si ya no está: se aprobó o se quitó. */
    suspend fun find(target: IdentifyRoute): IdentifySubject? =
        if (target.seriesId != null || target.volumeId != null) {
            series.shelf.first().subjectOf(target)
        } else {
            filesSubject(review.pending.first().inOrderOf(target.fileIds))
        }
}
