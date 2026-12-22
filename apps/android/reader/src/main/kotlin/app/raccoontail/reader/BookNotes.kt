package app.raccoontail.reader

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Document
import org.jsoup.nodes.Element
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.use

/** Etiquetas HTML que pueden contener una nota entera. */
private const val NOTE_BLOCKS = "p, li, dd, td, aside, div"

/** Por encima de esto no es una nota sino un trozo de capítulo. */
private const val MAX_NOTE_LENGTH = 3000

/**
 * Texto de la nota a la que lleva [target] al tocarlo en el archivo [from], o `null` si
 * el enlace no lleva a una nota.
 *
 * Los EPUB de fans no suelen marcar sus notas, así que se reconocen por dos señales:
 * enlazan de vuelta al número que las llamó y van después de él en el libro. La segunda
 * distingue la nota del enlace contrario, el que vuelve de la nota al texto.
 */
internal suspend fun Publication.findNote(target: Url, from: Url): String? =
    withContext(Dispatchers.IO) {
        val targetId = target.fragment ?: return@withContext null
        val targetFile = target.removeFragment()
        val fromFile = from.removeFragment()

        val targetPage = readPage(targetFile) ?: return@withContext null
        val anchor = targetPage.getElementById(targetId) ?: return@withContext null
        val block =
            (if (anchor.`is`(NOTE_BLOCKS)) anchor else anchor.closest(NOTE_BLOCKS))
                ?: return@withContext null

        // Primera señal: dentro de la nota hay un enlace al número que la llamó.
        val backLink =
            block.select("a[href]").firstNotNullOfOrNull { link ->
                Url(link.attr("href"))
                    ?.let { href -> targetFile.resolve(href) }
                    ?.takeIf { it.removeFragment().isEquivalent(fromFile) && it.fragment != null }
            } ?: return@withContext null

        // Segunda señal: la nota va después de ese número.
        val isAfterCall =
            if (targetFile.isEquivalent(fromFile)) {
                val call = targetPage.getElementById(backLink.fragment!!)
                val elements = targetPage.allElements
                call != null && elements.indexOf(anchor) > elements.indexOf(call)
            } else {
                val targetIndex = readingOrder.indexOfFirstWithHref(targetFile)
                val fromIndex = readingOrder.indexOfFirstWithHref(fromFile)
                // Un archivo de notas puede no estar en el orden de lectura.
                targetIndex == null || (fromIndex != null && targetIndex > fromIndex)
            }
        if (!isAfterCall) return@withContext null

        block.noteText().takeIf { it.isNotBlank() && it.length <= MAX_NOTE_LENGTH }
    }

private suspend fun Publication.readPage(file: Url): Document? {
    val bytes = get(file)?.use { resource -> resource.read().getOrElse { null } } ?: return null
    return Jsoup.parse(bytes.decodeToString())
}

/** Texto de la nota, con sus párrafos separados y sin flechas para volver ("↩"). */
private fun Element.noteText(): String {
    val note = clone()
    note
        .select("a")
        .filter { link -> link.text().none(Char::isLetterOrDigit) }
        .forEach { link -> link.remove() }
    val paragraphs = note.select("p").ifEmpty { listOf(note) }
    return paragraphs.map { it.text() }.filter { it.isNotBlank() }.joinToString("\n\n")
}
