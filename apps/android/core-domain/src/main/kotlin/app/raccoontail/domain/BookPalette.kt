package app.raccoontail.domain

import kotlin.math.roundToInt

private const val WHITE = 0xFFFFFF

/** El tono más oscuro al que llega un color para poder leerse sobre un fondo claro. */
private const val DEEPEST = 0x14161F

/** Contraste de los textos suaves: un poco más que el mínimo de 4,5. */
private const val SOFT_TEXT = 4.6

/** Contraste mínimo de una marca sin texto, como la cinta, según la norma WCAG. */
private const val VISIBLE = 3.0

/** Desde esta luz, un fondo cuenta como claro. */
private const val LIGHT_BACKGROUND = 0.3

/**
 * Los colores con los que el lector se viste de la obra. Van como 0xRRGGBB.
 *
 * @property main el del lomo: faja, cinta y botón principal. [onMain] es el texto encima.
 * @property accent el segundo color de la portada: los filetes de la faja.
 * @property mark [main], ajustado para que se distinga sobre [paper]: barras y cintas.
 * @property remaining lo que falta por leer en la barra de progreso.
 * @property background fondo de una pantalla entera, como el fin del tomo.
 * @property paper fondo de los controles. [paperStrong] es el de sus botones.
 * @property sheet fondo de las hojas que suben desde abajo.
 * @property line líneas y bordes finos.
 * @property page fondo de página "Tomo". [onPage] es su texto.
 */
data class BookPalette(
    val main: Int,
    val onMain: Int,
    val accent: Int,
    val mark: Int,
    val remaining: Int,
    val background: Int,
    val onBackground: Int,
    val onBackgroundSoft: Int,
    val paper: Int,
    val paperStrong: Int,
    val sheet: Int,
    val line: Int,
    val onPaper: Int,
    val onPaperSoft: Int,
    val page: Int,
    val onPage: Int
)

/**
 * Los colores de un tomo a partir de los de su portada: [spine], el del lomo, y [accent], el
 * segundo. Es `null` si la portada no da color o aún no se ha calculado: entonces van los
 * tonos de la app.
 */
fun bookPalette(spine: Int?, accent: Int?, dark: Boolean): BookPalette? {
    if (spine == null || spine == PAPER_SPINE || spine == DARK_SPINE) return null

    /** Un tono de la app teñido con el color de la obra: [part] va de 0 a 1. */
    fun tinted(light: Int, darkTone: Int, part: Double, darkPart: Double = part): Int =
        if (dark) mix(spine, darkTone, darkPart) else mix(spine, light, part)

    val background = tinted(0xF6F6F7, 0x10131B, 0.20, darkPart = 0.12)
    val paper = tinted(0xFCFAF6, 0x1A1E29, 0.10, darkPart = 0.18)
    val paperStrong = tinted(0xF1E8DC, 0x262B3A, 0.28, darkPart = 0.26)
    val text = tinted(0x1E2130, 0xF7F2EA, 0.14, darkPart = 0.0)
    val softText = tinted(0x454A5A, 0xC3C8D6, 0.16)
    val mark = readableOn(spine, paper, VISIBLE)
    return BookPalette(
        main = spine,
        onMain = spineTextColor(spine),
        accent = accent ?: mix(spine, WHITE, 0.45),
        mark = mark,
        remaining = mix(mark, paper, 0.30),
        background = background,
        onBackground = text,
        onBackgroundSoft = readableOn(softText, background, SOFT_TEXT),
        paper = paper,
        paperStrong = paperStrong,
        sheet = tinted(0xFFFFFF, 0x12151D, 0.03, darkPart = 0.09),
        line = tinted(0xCFC4B4, 0x5A617A, 0.40),
        onPaper = text,
        onPaperSoft = readableOn(softText, paperStrong, SOFT_TEXT),
        page = tinted(0xFFFFFF, 0x121212, 0.13),
        onPage = tinted(0x1B1C20, 0xE2DFDA, 0.12, darkPart = 0.0)
    )
}

/**
 * [color], oscurecido o aclarado lo justo para que contraste con [background] al menos
 * [atLeast]. Si ya contrasta, no cambia.
 */
fun readableOn(color: Int, background: Int, atLeast: Double): Int {
    val limit = if (background.luminance > LIGHT_BACKGROUND) DEEPEST else WHITE
    return (0..20)
        .map { step -> mix(limit, color, step * 0.05) }
        .firstOrNull { contrast(it, background) >= atLeast }
        ?: limit
}

/** Mezcla dos colores. [part] es cuánto pone [color], de 0 a 1; el resto lo pone [base]. */
fun mix(color: Int, base: Int, part: Double): Int =
    color.channels.zip(base.channels).fold(0) { mixed, (one, other) ->
        (mixed shl 8) or (one * part + other * (1 - part)).roundToInt()
    }
