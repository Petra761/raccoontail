package app.raccoontail.domain

import java.text.Normalizer

/** Con más series que estas, los tomos por los que se va alargarían demasiado la lista. */
private const val MAX_SERIES_WITH_VOLUME = 3

/** Dónde está lo que se buscó. */
enum class MatchSource {
    /** En el título que se muestra. */
    MAIN_TITLE,

    /** En otro de los títulos de la serie. */
    OTHER_TITLE,
    FILE_NAME
}

/**
 * El texto en el que está lo que se buscó.
 *
 * @property ranges qué partes de [text] coinciden, para resaltarlas.
 */
data class SearchMatch(val text: String, val ranges: List<IntRange>, val source: MatchSource)

data class SeriesResult(val series: ShelfSeries, val match: SearchMatch)

/**
 * Un tomo que se puede abrir directamente.
 *
 * @property match es `null` si sale por ser de una serie que coincide.
 */
data class VolumeResult(val series: ShelfSeries, val volume: ShelfVolume, val match: SearchMatch?)

/** @property pendingCount cuántos libros en revisión coinciden. */
data class SearchResults(
    val series: List<SeriesResult> = emptyList(),
    val volumes: List<VolumeResult> = emptyList(),
    val pendingCount: Int = 0
) {
    val isEmpty: Boolean get() = series.isEmpty() && volumes.isEmpty() && pendingCount == 0
}

/**
 * Busca en la biblioteca por cualquier título de cada serie y por los nombres de los archivos.
 *
 * Prepara los textos una sola vez: mientras se escribe, cada letra es una búsqueda.
 */
class LibrarySearch(shelf: List<ShelfSeries>, pending: List<PendingBook>) {
    private val shelf = shelf.map(::SearchableSeries)
    private val pending = pending.map(::SearchableBook)

    fun find(text: String): SearchResults {
        val query = SearchQuery(text)
        if (query.words.isEmpty()) return SearchResults()

        val found =
            shelf
                .mapNotNull { it.find(query) }
                .sortedWith(
                    // Primero los que empiezan por lo escrito; después, lo más reciente.
                    compareBy<Found> { it.match.ranges.first().first != 0 }
                        .thenByDescending(nullsFirst()) { it.series.lastActivityAt }
                )
        val series = found.filter { !it.series.isStandalone }
        val showCurrent = query.volumeNumber == null && series.size <= MAX_SERIES_WITH_VOLUME
        return SearchResults(
            series = series.map { SeriesResult(it.series, it.match) },
            volumes = found.flatMap { it.volumes(showCurrent) },
            pendingCount = pending.count { it.matches(query) }
        )
    }
}

/** Lo que se escribió. "makeine tomo 3" también se busca como el tomo 3 de "makeine". */
private class SearchQuery(text: String) {
    private val parsed = parseTitle(text)

    val words = words(text)
    val volumeNumber = parsed.volumeNumber
    val titleWords = if (volumeNumber == null) emptyList() else words(parsed.title.orEmpty())

    private fun words(text: String) =
        SearchableText(text).key.split(' ').filter { it.isNotEmpty() }.distinct()
}

/** Una serie que coincide, y los tomos que lo hacen por sí mismos. */
private class Found(
    val series: ShelfSeries,
    val match: SearchMatch,
    val matchingVolumes: List<VolumeResult>
) {
    fun volumes(showCurrent: Boolean): List<VolumeResult> = when {
        series.isStandalone -> listOf(VolumeResult(series, series.volumes.single(), match))

        matchingVolumes.isNotEmpty() -> matchingVolumes

        showCurrent &&
            match.source != MatchSource.FILE_NAME &&
            series.status != ReadingStatus.FINISHED ->
            listOf(VolumeResult(series, series.currentVolume, match = null))

        else -> emptyList()
    }
}

private class SearchableSeries(private val series: ShelfSeries) {
    private val titles =
        listOf(SearchableText(series.title) to MatchSource.MAIN_TITLE) +
            series.otherTitles.map { SearchableText(it) to MatchSource.OTHER_TITLE }
    private val files =
        series.volumes.flatMap { volume -> volume.files.map { volume to fileText(it.fileName) } }

    fun find(query: SearchQuery): Found? {
        val title = findTitle(query.words) ?: findTitle(query.titleWords)
        val byFile = volumesByFile(query)
        val match = title ?: byFile.firstOrNull()?.match ?: return null

        val byNumber =
            series.volumes
                .filter { query.volumeNumber != null && it.number == query.volumeNumber }
                .filter { findTitle(query.titleWords) != null }
                .map { VolumeResult(series, it, match = null) }
        return Found(
            series,
            match,
            // Si coinciden varios archivos basta con la serie: es parte de un nombre común.
            byNumber.ifEmpty { byFile.takeIf { it.size == 1 }.orEmpty() }
        )
    }

    private fun findTitle(words: List<String>): SearchMatch? =
        titles.firstNotNullOfOrNull { (text, source) -> text.find(words, source) }

    private fun volumesByFile(query: SearchQuery): List<VolumeResult> = files
        .mapNotNull { (volume, name) ->
            val sameNumber = query.volumeNumber != null && volume.number == query.volumeNumber
            val match =
                name.find(query.words, MatchSource.FILE_NAME)
                    ?: name.find(query.titleWords, MatchSource.FILE_NAME).takeIf { sameNumber }
            match?.let { VolumeResult(series, volume, it) }
        }.distinctBy { it.volume.id }
}

private class SearchableBook(private val book: PendingBook) {
    private val texts =
        listOfNotNull(book.title, book.secondTitle).map(::SearchableText) +
            fileText(book.fileName)

    fun matches(query: SearchQuery): Boolean = texts.any { it.contains(query.words) } ||
        (
            query.volumeNumber != null &&
                book.volumeNumber == query.volumeNumber &&
                texts.any { it.contains(query.titleWords) }
            )
}

/** Un texto preparado para buscar en él sin que importen mayúsculas, tildes ni signos. */
private class SearchableText(
    text: String,
    /** Desde aquí no se busca. */
    end: Int = text.length
) {
    // Une cada letra con su tilde, por si venían separadas.
    private val shown = Normalizer.normalize(text, Normalizer.Form.NFC)

    /** Solo letras, números y espacios. */
    val key: String

    /** En qué lugar de [shown] está cada letra de [key]. */
    private val positions: List<Int>

    init {
        val letters = StringBuilder()
        val from = mutableListOf<Int>()
        shown.forEachIndexed { index, letter ->
            if (index >= end) return@forEachIndexed
            for (simple in letter.simplified()) {
                letters.append(simple)
                from += index
            }
        }
        key = letters.toString()
        positions = from
    }

    fun contains(words: List<String>): Boolean = words.isNotEmpty() && words.all { it in key }

    /** Las partes que coinciden con [words], o `null` si falta alguna. */
    fun find(words: List<String>, source: MatchSource): SearchMatch? {
        if (!contains(words)) return null
        val ranges =
            words
                .map { word ->
                    val start = key.indexOf(word)
                    positions[start]..positions[start + word.length - 1]
                }.sortedBy { it.first }
        return SearchMatch(shown, ranges.joinOverlapping(), source)
    }
}

/** El nombre de un archivo. La extensión se muestra, pero no se busca. */
private fun fileText(fileName: String) =
    SearchableText(fileName, end = fileName.substringBeforeLast('.').length)

/** Una letra sin mayúscula ni tilde. Los signos se quitan y los espacios se conservan. */
private fun Char.simplified(): String = when {
    isWhitespace() -> " "
    isLetterOrDigit() -> withoutAccents(lowercase())
    else -> ""
}

/** Dos palabras pueden coincidir en el mismo sitio: "make" y "makeine". */
private fun List<IntRange>.joinOverlapping(): List<IntRange> = fold(emptyList()) { joined, range ->
    val last = joined.lastOrNull()
    if (last != null && range.first <= last.last) {
        joined.dropLast(1) + listOf(last.first..maxOf(last.last, range.last))
    } else {
        joined + listOf(range)
    }
}
