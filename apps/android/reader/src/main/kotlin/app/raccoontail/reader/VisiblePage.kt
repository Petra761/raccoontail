package app.raccoontail.reader

import org.json.JSONException
import org.json.JSONObject
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url

// Un marcador es de un punto del texto. El número de página y el porcentaje no sirven para
// recordarlo: con otra letra, el mismo porcentaje cae en otra página. Lo que nunca cambia es
// cuántos caracteres hay antes, y eso es lo que se guarda.

/** Con qué nombre se guarda en el marcador cuántos caracteres tiene antes. */
private const val TEXT_POSITION = "textPosition"

/** Letras del nombre de un marcador. */
private const val LABEL_LENGTH = 80

/**
 * Recorre el archivo interno contando caracteres (una imagen cuenta como uno) y responde cuáles
 * son el primero y el último que se ven, y el texto con el que empieza la página.
 */
private const val MEASURE =
    """
    (function() {
        var width = window.innerWidth, height = window.innerHeight;
        function isSeen(r) {
            var x = (r.left + r.right) / 2, y = (r.top + r.bottom) / 2;
            return r.width > 0 && r.height > 0 && x >= 0 && x <= width && y >= 0 && y <= height;
        }
        function touches(r) {
            return r.right > 0 && r.left < width && r.bottom > 0 && r.top < height;
        }
        var walker = document.createTreeWalker(
            document.body, NodeFilter.SHOW_TEXT | NodeFilter.SHOW_ELEMENT);
        var range = document.createRange();
        var count = 0, first = -1, last = -1, startNode = null, startIndex = 0, node;
        function mark(position) { if (first < 0) first = position; last = position; }
        while ((node = walker.nextNode())) {
            if (node.nodeType === Node.ELEMENT_NODE) {
                if (node.localName === 'img' || node.localName === 'image') {
                    if (isSeen(node.getBoundingClientRect())) mark(count);
                    count++;
                }
                continue;
            }
            var data = node.data;
            range.selectNodeContents(node);
            if (Array.prototype.some.call(range.getClientRects(), touches)) {
                for (var i = 0; i < data.length; i++) {
                    if (/\s/.test(data[i])) continue;
                    range.setStart(node, i);
                    range.setEnd(node, i + 1);
                    if (!isSeen(range.getBoundingClientRect())) continue;
                    mark(count + i);
                    if (!startNode) { startNode = node; startIndex = i; var base = count; }
                }
            }
            count += data.length;
        }
        if (first < 0) return {first: count, last: count, position: count, text: '', before: ''};
        if (!startNode) return {first: first, last: last, position: first, text: '', before: ''};
        var block = startNode.parentElement;
        while (block !== document.body && getComputedStyle(block).display.indexOf('inline') === 0) {
            block = block.parentElement;
        }
        range.selectNodeContents(block);
        range.setStart(startNode, startIndex);
        var text = range.toString().slice(0, 200);
        range.selectNodeContents(block);
        range.setEnd(startNode, startIndex);
        var before = range.toString().slice(-40);
        return {first: first, last: last, position: base + startIndex, text: text, before: before};
    })()
    """

/**
 * Lo que se ve ahora mismo de un archivo interno del libro.
 *
 * @property first el primer carácter visible, contando desde el principio del archivo.
 * @property position dónde empieza su texto. Es [first], salvo que la página empiece por una
 *   imagen.
 * @property text el texto con el que empieza, o vacío si solo hay imágenes.
 * @property before lo que va justo antes, para no confundirlo con otra frase igual.
 */
internal data class VisiblePage(
    val href: Url,
    val first: Int,
    val last: Int,
    val position: Int,
    val text: String,
    val before: String
) {
    /** El inicio de la frase, para la lista de marcadores. */
    val label: String?
        get() {
            val line = text.replace(Regex("\\s+"), " ").trim()
            if (line.length <= LABEL_LENGTH) return line.ifEmpty { null }
            val cut = line.take(LABEL_LENGTH + 1).substringBeforeLast(' ', line.take(LABEL_LENGTH))
            return cut.trimEnd(' ', ',', ';', ':') + "…"
        }

    /** [mark] está en un sitio marcado de esta página. */
    fun contains(mark: Locator): Boolean {
        val markPosition = (mark.locations[TEXT_POSITION] as? Number)?.toInt() ?: return false
        return mark.href.isEquivalent(href) && markPosition in first..last
    }

    /** El sitio que se guarda al marcar esta página. [page] es donde dice Readium que está. */
    fun toBookmark(page: Locator): Locator = page.copy(
        locations =
            page.locations.copy(
                otherLocations = page.locations.otherLocations + (TEXT_POSITION to position)
            ),
        // Con el texto, Readium lo encuentra aunque cambie la letra.
        text =
            if (text.isBlank()) {
                Locator.Text()
            } else {
                Locator.Text(before = before.ifEmpty { null }, highlight = text)
            }
    )
}

/** Entiende lo que responde [MEASURE] sobre el archivo [href]. */
internal fun visiblePageFrom(answer: String?, href: Url): VisiblePage? = try {
    val page = JSONObject(answer.orEmpty())
    VisiblePage(
        href = href,
        first = page.getInt("first"),
        last = page.getInt("last"),
        position = page.getInt("position"),
        text = page.getString("text"),
        before = page.getString("before")
    )
} catch (_: JSONException) {
    // La página aún no estaba lista.
    null
}

@OptIn(ExperimentalReadiumApi::class)
internal suspend fun EpubNavigatorFragment.visiblePage(): VisiblePage? {
    val href = currentLocator.value.href.removeFragment()
    val answer = evaluateJavascript(MEASURE)
    // Si mientras tanto se pasó a otro archivo, lo medido no se sabe de cuál es.
    return visiblePageFrom(answer, href)?.takeIf { currentLocator.value.href.isEquivalent(href) }
}
