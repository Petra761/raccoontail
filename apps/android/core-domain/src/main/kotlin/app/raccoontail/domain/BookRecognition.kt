package app.raccoontail.domain

/**
 * Lo que se sabe de un archivo antes de reconocerlo.
 *
 * @property folderName la carpeta donde está. Es la pista más débil: el usuario puede tener
 *   varias series en una.
 * @property title título que trae el libro por dentro, igual que [series], [volumeNumber] y
 *   [subjects], sus géneros.
 */
data class BookClues(
    val fileName: String,
    val folderName: String? = null,
    val title: String? = null,
    val series: String? = null,
    val volumeNumber: Double? = null,
    val subjects: List<String> = emptyList()
)

/** Otro nombre de una serie. [isFileName] es `true` si salió del nombre del archivo. */
data class KnownTitle(val title: String, val isFileName: Boolean)

/**
 * Qué libro parece ser un archivo.
 *
 * @property title título de la serie o, si no es de ninguna, del libro.
 * @property volumeNumber es `null` si no se sabe o si el libro no pertenece a una serie.
 * @property isTitleSure el título sale del libro o de su nombre, y no solo de la carpeta.
 * @property isVolumeSure las pistas del tomo están y no se contradicen.
 */
data class RecognizedBook(
    val title: String,
    val volumeNumber: Double?,
    val kind: SeriesKind,
    val otherTitles: List<KnownTitle>,
    val isTitleSure: Boolean,
    val isVolumeSure: Boolean
) {
    /** Lo tiene que mirar el usuario antes de aprobarlo. */
    val needsCheck: Boolean get() = !isTitleSure || !isVolumeSure
}

private val LIGHT_NOVEL =
    Regex("""[\[(]\s*(?:LN|NL)\s*[])]|light\s*novel|novela\s*ligera""", RegexOption.IGNORE_CASE)

/** Títulos que ponen los programas cuando nadie escribe uno. */
private val PLACEHOLDER_TITLES =
    setOf("unknown", "untitled", "desconocido", "sintitulo", "title", "titulo")

/**
 * Deduce la obra y el tomo. Las reglas y los EPUB reales de los que salieron están en
 * docs/biblioteca-y-estantes.md, sección "Pistas que usa la propuesta automática".
 */
fun recognizeBook(clues: BookClues): RecognizedBook {
    val series = clues.series?.takeUnless(::isPlaceholder)?.let { cleanTitle(it) ?: it }
    val inside =
        clues.title?.takeUnless(::isPlaceholder)?.let(::parseTitle) ?: TitleAndVolume(null, null)
    val file = parseFileName(clues.fileName)

    val titleInside = series ?: inside.title
    val title =
        titleInside
            ?: file.title
            ?: clues.folderName?.let(::cleanTitle)
            ?: clues.fileName.substringBeforeLast('.')

    // Sin serie, el número que trae el libro no se sabe de qué es.
    val seriesVolume = clues.volumeNumber.takeIf { series != null }
    val volumeNumber = seriesVolume ?: inside.volumeNumber ?: file.volumeNumber

    return RecognizedBook(
        title = title,
        volumeNumber = volumeNumber,
        kind = kindOf(clues, volumeNumber),
        otherTitles =
            listOfNotNull(
                inside.title?.let { KnownTitle(it, isFileName = false) },
                file.title?.let { KnownTitle(it, isFileName = true) }
            ).distinctBy { titleKey(it.title) }.filter { titleKey(it.title) != titleKey(title) },
        isTitleSure = titleInside != null || file.title != null,
        // Solo puede faltar el tomo de un libro suelto, que trae su título dentro.
        isVolumeSure =
            if (volumeNumber == null) {
                series == null && inside.title != null
            } else {
                !volumesDisagree(seriesVolume, inside.volumeNumber, file.volumeNumber)
            }
    )
}

private fun isPlaceholder(title: String) = title.isBlank() || titleKey(title) in PLACEHOLDER_TITLES

/**
 * Las dos primeras pistas que haya tienen que coincidir. Si la serie y el título de dentro
 * están de acuerdo, el nombre del archivo no cuenta: algunos grupos numeran de otra manera
 * (el tomo 4 de la segunda parte puede llamarse "Vol 15").
 */
private fun volumesDisagree(vararg volumes: Double?): Boolean =
    volumes.filterNotNull().take(2).distinct().size > 1

private fun kindOf(clues: BookClues, volumeNumber: Double?): SeriesKind {
    val texts = clues.subjects + listOfNotNull(clues.series, clues.title, clues.fileName)
    val saysLightNovel = texts.any { it.contains(LIGHT_NOVEL) }
    return if (saysLightNovel || volumeNumber != null) SeriesKind.LIGHT_NOVEL else SeriesKind.OTHER
}
