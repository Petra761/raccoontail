package app.raccoontail.reader

import app.raccoontail.data.book.TocEntry

/**
 * Una parte del libro según su índice. Ocupa de [start] a [end], de 0 a 1.
 *
 * @property title es `null` en lo que va antes de la primera entrada del índice.
 * @property level 0 para un capítulo, 1 para un subcapítulo, y así.
 */
internal data class BookSection(
    val title: String?,
    val level: Int,
    val start: Float,
    val end: Float
)

/**
 * En qué punto del libro, de 0 a 1, empieza cada uno de sus archivos internos.
 *
 * @param positionsPerFile cuánto ocupa cada uno. Readium lo cuenta en posiciones: una por cada
 *   1024 letras, más o menos.
 */
internal fun fileStarts(positionsPerFile: List<Int>): List<Float> {
    val total = positionsPerFile.sum()
    if (total == 0) return emptyList()
    return positionsPerFile.runningFold(0, Int::plus).dropLast(1).map { it.toFloat() / total }
}

/** Reparte el libro entre las entradas de su índice. Sin índice, es todo una sola parte. */
internal fun bookSections(toc: List<TocEntry>, fileStarts: List<Float>): List<BookSection> {
    // Readium no dice en qué punto del archivo empieza cada una: cuenta la primera.
    val entries =
        toc
            .filter { entry -> entry.readingOrderIndex in fileStarts.indices }
            .distinctBy { it.readingOrderIndex }
            .sortedBy { it.readingOrderIndex }
    val starts = entries.map { fileStarts[it.readingOrderIndex!!] }
    val sections =
        entries.mapIndexed { index, entry ->
            BookSection(entry.title, entry.level, starts[index], starts.getOrElse(index + 1) { 1f })
        }
    val before = starts.firstOrNull() ?: 1f
    return if (before > 0f) listOf(BookSection(null, 0, 0f, before)) + sections else sections
}

/** El nombre de la parte que hay en [progress], de 0 a 1. */
internal fun List<BookSection>.titleAt(progress: Float): String? =
    lastOrNull { it.start <= progress }?.title

/**
 * Las porciones de la barra de progreso: una por capítulo. Las que no llegan a [smallest] no se
 * verían, así que las seguidas se juntan, y la que aun así no llega se une a su vecina.
 */
internal fun segments(
    sections: List<BookSection>,
    smallest: Float
): List<ClosedFloatingPointRange<Float>> {
    val chapters = sections.chapters()
    val starts = chapters.map { it.start }
    val lengths = starts.zip(starts.drop(1) + 1f) { start, next -> next - start }

    val kept = mutableListOf<Float>()
    starts.forEachIndexed { index, start ->
        val followsShort = index > 0 && lengths[index - 1] < smallest
        // Entre dos cortas no se corta.
        if (!(followsShort && lengths[index] < smallest)) kept += start
    }
    // Las que siguen siendo cortas se unen a la que sigue, y la última, a la anterior.
    val edges = mutableListOf(0f)
    for (start in kept.drop(1)) if (start - edges.last() >= smallest) edges += start
    if (edges.size > 1 && 1f - edges.last() < smallest) edges.removeAt(edges.lastIndex)
    return (edges + 1f).zipWithNext { start, end -> start..end }
}

/** Los capítulos, sin lo que llevan dentro. Si uno solo contiene a todos, los de dentro. */
private fun List<BookSection>.chapters(): List<BookSection> {
    val levels = map { it.level }.distinct().sorted()
    return levels
        .map { level -> filter { it.level <= level } }
        .firstOrNull { chapters -> chapters.count { it.title != null } > 1 }
        ?: this
}
