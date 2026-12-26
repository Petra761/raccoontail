package app.raccoontail.domain

import java.text.Normalizer

/**
 * Lo que dice un texto como "Overlord - Vol. 03 [Grupo]": título "Overlord" y tomo 3.
 * Cada dato es `null` si el texto no lo trae.
 */
internal data class TitleAndVolume(val title: String?, val volumeNumber: Double?)

/** Número de tomo: "3", "03", "4.5" o "4,5". */
private const val NUMBER = """0*(\d{1,3}(?:[.,]\d{1,2})?)"""

/** "Vol. 3", "Tomo 3", "v03"... La v y la t sueltas van pegadas al número. */
private val MARKED_VOLUME =
    Regex(
        """(?<![\p{L}\p{N}])(?:(?:volumen|volume|vol|tomo|libro|book)[\s.:#-]*|[vt]\.?)""" +
            NUMBER + """(?![\p{L}\p{N}])""",
        RegexOption.IGNORE_CASE
    )

/** "Overlord 03", "Overlord #3", "m4k3ine001" o "86 01": tras un número hace falta espacio. */
private val VOLUME_AT_END =
    Regex("""^(.*[^\d\s.,#-]|.*\d(?=\s))[\s.,#-]*?(\d{1,3}(?:[.,]\d{1,2})?)$""")

/** "03 Overlord", "3. Overlord" o "3 - Overlord", pero no "100 años de soledad". */
private val VOLUME_AT_START =
    Regex("""^(0\d{1,2}(?:[.,]\d{1,2})?|\d{1,3}(?=\s*[.-]\s))[\s.-]+(.*\p{L}.*)$""")

private val ONLY_NUMBER = Regex("""\d{1,3}(?:[.,]\d{1,2})?""")

/** "[Vlady]", "(2021)" o "【NL】": grupo de traducción, año, tipo de obra... */
private val TAG = Regex("""\[[^\]]*]|\([^)]*\)|【[^】]*】""")

private val SPACES = Regex("""\s+""")
private val EDGES = charArrayOf(' ', '-', '–', '—', '_', '.', ',', ':', ';', '#', '|', '~', '·')

/** Un punto que separa palabras, no los decimales de "4.5". */
private val WORD_DOT = Regex("""(?<!\d)\.|\.(?!\d)""")

/** Letras escritas con números, como en "m4k3ine". */
private val LETTER_DIGITS =
    mapOf('0' to 'o', '1' to 'i', '3' to 'e', '4' to 'a', '5' to 's', '7' to 't')
private val DISGUISED_WORD = Regex("""\p{L}+(?:\d+\p{L}+)+""")

/** Tildes y diéresis sueltas. Las marcas del japonés no: cambian la letra. */
private val ACCENTS = Regex("""[\u0300-\u036f]""")

/** Quita las etiquetas y lo que sobra en los bordes. Es `null` si no queda nada. */
internal fun cleanTitle(text: String): String? =
    text.replace(TAG, " ").replace(SPACES, " ").trim(*EDGES).ifEmpty { null }

/** Lee el título y el tomo en un título escrito dentro del libro. */
internal fun parseTitle(text: String): TitleAndVolume {
    val clean = cleanTitle(text) ?: return TitleAndVolume(null, null)

    MARKED_VOLUME.find(clean)?.let { match ->
        // Lo que va después suele ser el subtítulo o el grupo; solo sirve si no hay nada antes.
        val before = cleanTitle(clean.substring(0, match.range.first))
        val after = cleanTitle(clean.substring(match.range.last + 1))
        return TitleAndVolume(before ?: after, match.groupValues[1].toVolumeNumber())
    }
    VOLUME_AT_END.find(clean)?.let { match ->
        val (title, number) = match.destructured
        // "Fahrenheit 451" es un título; "makeine001" es un tomo.
        if (number.startsWith("0") || number.toVolumeNumber() < 100) {
            return TitleAndVolume(cleanTitle(title), number.toVolumeNumber())
        }
    }
    VOLUME_AT_START.find(clean)?.let { match ->
        val (number, title) = match.destructured
        return TitleAndVolume(cleanTitle(title), number.toVolumeNumber())
    }
    return TitleAndVolume(clean, null)
}

/** Lee el título y el tomo en el nombre de un archivo, que se escribe con menos cuidado. */
internal fun parseFileName(fileName: String): TitleAndVolume {
    var name = fileName.substringBeforeLast('.').replace('_', ' ')
    // "Makiene-V02-Vlady": sin espacios, los guiones y los puntos separan las palabras.
    if (' ' !in name.trim()) name = name.replace('-', ' ').replace(WORD_DOT, " ")

    val clean = cleanTitle(name)
    if (clean != null && ONLY_NUMBER.matches(clean)) {
        return TitleAndVolume(null, clean.toVolumeNumber())
    }
    val parsed = parseTitle(name)
    return parsed.copy(title = parsed.title?.replace(DISGUISED_WORD) { it.value.undisguised() })
}

/** "m4k3ine" → "makeine". Si algún número no parece una letra, se queda como está. */
private fun String.undisguised(): String = if (all { it.isLetter() || it in LETTER_DIGITS }) {
    map { LETTER_DIGITS[it] ?: it }.joinToString("")
} else {
    this
}

private fun String.toVolumeNumber(): Double = replace(',', '.').toDouble()

/**
 * Clave para comparar títulos: sin mayúsculas, tildes, espacios ni signos. Dos títulos con
 * la misma clave son de la misma serie.
 */
fun titleKey(title: String): String {
    val lowercase = title.lowercase()
    val key = withoutAccents(lowercase).filter { it.isLetterOrDigit() }
    return key.ifEmpty { lowercase }
}

/** "rebelión" → "rebelion". */
internal fun withoutAccents(text: String): String = Normalizer
    .normalize(text, Normalizer.Form.NFD)
    .replace(ACCENTS, "")
    .let { Normalizer.normalize(it, Normalizer.Form.NFC) }
