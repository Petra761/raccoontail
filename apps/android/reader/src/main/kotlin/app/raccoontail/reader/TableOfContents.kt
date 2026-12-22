package app.raccoontail.reader

import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref

/** Una línea del índice del libro. */
internal data class TocEntry(
    val title: String,
    /** 0 para un capítulo, 1 para un subcapítulo, y así. */
    val level: Int,
    /**
     * En cuál de los archivos internos del libro empieza, contando desde 0. Un EPUB
     * es una lista ordenada de archivos. Es `null` si el índice apunta a uno que no
     * está en esa lista.
     */
    val readingOrderIndex: Int?,
    /** Destino al que salta el lector al tocarla. */
    val link: Link
)

/** El índice del libro como lista simple: cada subcapítulo va detrás de su capítulo. */
internal fun Publication.tableOfContentsEntries(): List<TocEntry> =
    tableOfContents.flatMap { link -> entriesOf(link, level = 0) }

private fun Publication.entriesOf(link: Link, level: Int): List<TocEntry> {
    // "cap1.xhtml#parte2" apunta a un punto dentro de cap1.xhtml: aquí interesa el
    // archivo.
    val file = link.url().removeFragment()
    val entry =
        TocEntry(
            title = link.title?.takeIf { it.isNotBlank() } ?: file.toString(),
            level = level,
            readingOrderIndex = readingOrder.indexOfFirstWithHref(file),
            link = link
        )
    return listOf(entry) + link.children.flatMap { child -> entriesOf(child, level + 1) }
}

/**
 * Qué entrada del índice corresponde a la página que se está viendo: la última que
 * empieza en ese archivo o antes. Es `null` antes del primer capítulo.
 *
 * Si varias empiezan en el mismo archivo se elige la primera, porque Readium no dice
 * en cuál de ellas está la página.
 */
internal fun currentEntryIndex(entries: List<TocEntry>, readingOrderIndex: Int?): Int? {
    if (readingOrderIndex == null) return null
    val currentFile =
        entries
            .mapNotNull { it.readingOrderIndex }
            .filter { it <= readingOrderIndex }
            .maxOrNull() ?: return null
    return entries.indexOfFirst { it.readingOrderIndex == currentFile }
}
