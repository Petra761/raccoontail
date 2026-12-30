package app.raccoontail.review

import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry

/**
 * El grupo donde están ahora esos archivos. Se busca por ellos y no por el título porque el
 * usuario lo puede cambiar. Si se repartieron, el que tiene más. `null` si ya no queda.
 */
fun List<ReviewEntry>.groupOf(fileIds: List<Long>): ReviewEntry.SeriesGroup? =
    filterIsInstance<ReviewEntry.SeriesGroup>()
        .map { group -> group to group.books.count { it.fileId in fileIds } }
        .filter { (_, count) -> count > 0 }
        .maxByOrNull { (_, count) -> count }
        ?.first

/** Los libros nuevos de una caja. */
internal val ReviewEntry.pendingBooks: List<PendingBook>
    get() =
        when (this) {
            is ReviewEntry.SeriesGroup -> books
            is ReviewEntry.SameVolume -> listOf(book)
            is ReviewEntry.ExactCopy -> listOf(book)
            is ReviewEntry.Unreadable -> listOf(book)
            is ReviewEntry.Suggestion -> emptyList()
        }
