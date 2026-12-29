package app.raccoontail.ui

import android.icu.text.NumberFormat
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.formatVolume
import java.util.Locale

// Textos sobre libros que se repiten en varias pantallas.

@Composable
fun currentLocale(): Locale = LocalConfiguration.current.locales[0]

/** "Tomo 4" o, si no tiene número, [withoutNumber]. */
@Composable
fun volumeName(number: Double?, withoutNumber: String): String = if (number == null) {
    withoutNumber
} else {
    stringResource(R.string.volume_name, formatVolume(number, currentLocale()))
}

/** "tomos 1 a 3, 5", o `null` si ninguno tiene número. */
@Composable
fun volumeSummary(numbers: List<Double?>): String? {
    val known = numbers.filterNotNull().distinct()
    if (known.isEmpty()) return null

    val locale = currentLocale()
    val ranges =
        volumeRanges(known).map { range ->
            val first = formatVolume(range.start, locale)
            if (range.start == range.endInclusive) {
                first
            } else {
                val last = formatVolume(range.endInclusive, locale)
                stringResource(R.string.volume_range, first, last)
            }
        }
    return pluralStringResource(R.plurals.volume_summary, known.size, ranges.joinToString())
}

@Composable
fun kindName(kind: SeriesKind): String = stringResource(
    when (kind) {
        SeriesKind.LIGHT_NOVEL -> R.string.kind_light_novel
        SeriesKind.MANGA -> R.string.kind_manga
        SeriesKind.OTHER -> R.string.kind_other
    }
)

/**
 * Nombre del idioma [tag] ("es-MX"), como va dentro de una frase: "español". Se escribe en el
 * idioma de los textos de la app, que puede no ser el del celular.
 */
@Composable
fun languageName(tag: String?): String? {
    if (tag == null) return null
    return Locale
        .forLanguageTag(tag)
        .getDisplayLanguage(Locale.forLanguageTag(stringResource(R.string.app_language)))
        .ifEmpty { null }
}

/** El mismo nombre, para cuando va solo: "Español". */
@Composable
fun languageTitle(tag: String?): String? =
    languageName(tag)?.replaceFirstChar { it.titlecase(currentLocale()) }

/** Escribe [fraction] (de 0 a 1) como lo hace cada idioma: "60 %" o "60%". */
@Composable
fun formatPercent(fraction: Double): String =
    NumberFormat.getPercentInstance(currentLocale()).format(fraction)
