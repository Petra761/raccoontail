package app.raccoontail.reader

import androidx.core.graphics.blue
import androidx.core.graphics.green
import androidx.core.graphics.red
import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.domain.BookPalette
import kotlin.math.roundToInt
import org.readium.r2.navigator.epub.EpubNavigatorFragment
import org.readium.r2.navigator.epub.EpubPreferences
import org.readium.r2.navigator.epub.css.FontStyle
import org.readium.r2.navigator.epub.css.FontWeight
import org.readium.r2.navigator.preferences.Color
import org.readium.r2.navigator.preferences.FontFamily
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi

// Traduce lo elegido en la hoja de apariencia a lo que entiende Readium.

/** Una letra que trae la app: su nombre y cómo empiezan sus archivos en `assets/fonts`. */
internal enum class BundledFont(val family: String, val file: String) {
    SERIF("Noto Serif", "NotoSerif"),
    LEGIBLE("Atkinson Hyperlegible", "AtkinsonHyperlegible");

    fun path(variant: String) = "fonts/$file-$variant.ttf"
}

/** Colores de la página. */
internal data class PageColors(val page: Int, val text: Int) {
    /** El texto es más claro que la página. */
    val isDark: Boolean get() = brightness(text) > brightness(page)

    private fun brightness(color: Int) = color.red + color.green + color.blue
}

/** Sin [palette] no hay colores del tomo: se ve [PageBackground.LIGHT]. */
internal fun PageBackground.visibleWith(palette: BookPalette?): PageBackground =
    if (this == PageBackground.VOLUME && palette == null) PageBackground.LIGHT else this

internal fun PageBackground.colors(palette: BookPalette?): PageColors = when (this) {
    PageBackground.LIGHT -> PageColors(page = 0xFFFFFF, text = 0x1B1C20)

    PageBackground.DARK -> PageColors(page = 0x121212, text = 0xD9D9D9)

    PageBackground.TINTA -> PageColors(page = 0xE6ECF4, text = 0x2B2F3E)

    PageBackground.VOLUME ->
        if (palette == null) {
            PageBackground.LIGHT.colors(null)
        } else {
            PageColors(palette.page, palette.onPage)
        }
}

/**
 * Lo que no se cambió va en `null`, y manda el libro. `imageFilter` no se usa nunca: cambia los
 * colores de las ilustraciones.
 */
@OptIn(ExperimentalReadiumApi::class)
internal fun ReaderSettings.toEpubPreferences(palette: BookPalette?): EpubPreferences {
    val colors = background.colors(palette)
    return EpubPreferences(
        fontFamily =
            when (font) {
                ReaderFont.ORIGINAL -> null
                ReaderFont.SERIF -> FontFamily(BundledFont.SERIF.family)
                ReaderFont.SANS -> FontFamily.SANS_SERIF
                ReaderFont.LEGIBLE -> FontFamily(BundledFont.LEGIBLE.family)
            },
        fontSize = fontSize.takeIf { it != 100 }?.div(100.0),
        lineHeight = lineHeight?.let { (it * 10).roundToInt() / 10.0 },
        pageMargins = margins.takeIf { it != 100 }?.div(100.0),
        // Readium solo cambia el interlineado si se quitan los estilos del libro.
        publisherStyles = if (lineHeight != null) false else null,
        scroll = scroll,
        // En una página oscura, Readium también aclara los textos a los que el libro da color.
        theme = if (colors.isDark) Theme.DARK else Theme.LIGHT,
        backgroundColor = colors.page.toReadiumColor(),
        textColor = colors.text.toReadiumColor()
    )
}

/** Qué cambia respecto a [previous], o `null` si nada. Si son varias cosas, la que más se nota. */
@OptIn(ExperimentalReadiumApi::class)
internal fun EpubPreferences.changeFrom(previous: EpubPreferences): PageChange? = when {
    this == previous -> null
    scroll != previous.scroll -> PageChange.MODE
    fontFamily != previous.fontFamily -> PageChange.LETTER
    hasSameLayoutAs(previous) -> PageChange.PAPER
    else -> PageChange.RULER
}

/** El texto queda repartido igual: como mucho cambian los colores. */
@OptIn(ExperimentalReadiumApi::class)
internal fun EpubPreferences.hasSameLayoutAs(other: EpubPreferences): Boolean =
    withoutColors() == other.withoutColors()

@OptIn(ExperimentalReadiumApi::class)
private fun EpubPreferences.withoutColors() =
    copy(theme = null, backgroundColor = null, textColor = null)

/** Readium espera el color opaco: `0xAARRGGBB`. */
private fun Int.toReadiumColor() = Color(0xFF000000.toInt() or this)

/** Las letras que trae la app, para que las páginas puedan usarlas. */
@OptIn(ExperimentalReadiumApi::class)
internal fun EpubNavigatorFragment.Configuration.addBundledFonts() {
    servedAssets += "fonts/.*"
    for (font in BundledFont.entries) {
        addFontFamilyDeclaration(FontFamily(font.family)) {
            for ((variant, style, weight) in FontVariants) {
                addFontFace {
                    addSource(font.path(variant))
                    setFontStyle(style)
                    setFontWeight(weight)
                }
            }
        }
    }
}

@OptIn(ExperimentalReadiumApi::class)
private val FontVariants =
    listOf(
        Triple("Regular", FontStyle.NORMAL, FontWeight.NORMAL),
        Triple("Bold", FontStyle.NORMAL, FontWeight.BOLD),
        Triple("Italic", FontStyle.ITALIC, FontWeight.NORMAL),
        Triple("BoldItalic", FontStyle.ITALIC, FontWeight.BOLD)
    )
