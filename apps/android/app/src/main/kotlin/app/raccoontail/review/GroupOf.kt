package app.raccoontail.review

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
