package app.raccoontail.domain

import kotlin.math.abs
import kotlin.math.pow
import kotlin.math.sqrt

// Los colores van como 0xRRGGBB, sin transparencia.

/** Un color de la portada y cuántos puntos de la imagen ocupa. */
data class CoverColor(val rgb: Int, val population: Int)

/** Lomo crema, como el papel: para las portadas sin color y los libros sin portada. */
const val PAPER_SPINE = 0xF7F2EA

/** Lomo de las portadas casi negras. */
const val DARK_SPINE = 0x3A3E4A

private const val WHITE = 0xFFFFFF
private const val INK = 0x2B2F3E

/** Contraste mínimo de un texto con su fondo, según la norma de accesibilidad WCAG. */
private const val READABLE = 4.5

/** Por debajo, el color se ve gris. */
private const val LEAST_VIVID = 0.15

/** Fuera de este margen, el color se ve blanco o negro. */
private val VisibleLightness = 0.07..0.93

/** Gris medio, de 0 a 255, por debajo del cual una portada es oscura. */
private const val DARK_COVER = 90

/** Grados del círculo de color a partir de los cuales dos tonos se ven distintos. */
private const val DIFFERENT_HUE = 40

/** Elige el color del lomo entre los de la portada: el más presente, con ventaja a los vivos. */
fun spineColor(colors: List<CoverColor>): Int {
    val total = colors.sumOf { it.population }
    val main =
        colors
            .filter { it.rgb.isVivid }
            .maxByOrNull { sqrt(it.population.toDouble() / total) * (0.3 + it.rgb.vividness) }
            ?.rgb
            ?: return if (total > 0 && colors.isDark(total)) DARK_SPINE else PAPER_SPINE

    var spine = main
    while (contrast(spine, spineTextColor(spine)) < READABLE) spine = spine.darker()
    return spine
}

/**
 * El segundo color de la portada: el más presente entre los vivos de otro tono que [spine], el
 * del lomo. Es `null` si no hay ninguno.
 */
fun accentColor(colors: List<CoverColor>, spine: Int): Int? = colors
    .filter { it.rgb.isVivid && hueDistance(it.rgb, spine) >= DIFFERENT_HUE }
    .maxByOrNull { it.population }
    ?.rgb

/** El color del texto que mejor se lee sobre [background]: blanco o tinta. */
fun spineTextColor(background: Int): Int =
    if (contrast(background, WHITE) >= contrast(background, INK)) WHITE else INK

/** Contraste entre dos colores, de 1 (iguales) a 21 (blanco y negro). */
fun contrast(one: Int, other: Int): Double {
    val (darker, lighter) = listOf(one.luminance, other.luminance).sorted()
    return (lighter + 0.05) / (darker + 0.05)
}

internal val Int.channels get() = listOf(
    (this shr 16) and 0xFF,
    (this shr 8) and 0xFF,
    this and 0xFF
)

/** Ni gris, ni casi blanco, ni casi negro. */
private val Int.isVivid get() = vividness >= LEAST_VIVID && lightness in VisibleLightness

private val Int.vividness get() = (channels.max() - channels.min()) / 255.0

private val Int.lightness get() = (channels.max() + channels.min()) / 510.0

/** El tono, en grados del círculo de color: 0 es rojo, 120 verde y 240 azul. */
private val Int.hue: Double
    get() {
        val (red, green, blue) = channels
        val range = (channels.max() - channels.min()).toDouble()
        val sixth =
            when {
                range == 0.0 -> 0.0
                red == channels.max() -> (green - blue) / range
                green == channels.max() -> 2 + (blue - red) / range
                else -> 4 + (red - green) / range
            }
        return (sixth * 60 + 360) % 360
    }

/** Grados entre los tonos de dos colores, por el lado más corto: de 0 a 180. */
private fun hueDistance(one: Int, other: Int): Double {
    val distance = abs(one.hue - other.hue)
    return minOf(distance, 360 - distance)
}

/** Cuánta luz da un color, de 0 a 1. Es la fórmula de WCAG: el ojo ve más el verde. */
internal val Int.luminance: Double
    get() {
        val (red, green, blue) =
            channels.map { channel ->
                val value = channel / 255.0
                if (value <= 0.04045) value / 12.92 else ((value + 0.055) / 1.055).pow(2.4)
            }
        return 0.2126 * red + 0.7152 * green + 0.0722 * blue
    }

private fun Int.darker(): Int =
    channels.fold(0) { color, channel -> (color shl 8) or (channel * 0.94).toInt() }

private fun List<CoverColor>.isDark(total: Int): Boolean =
    sumOf { it.rgb.channels.average() * it.population } / total < DARK_COVER
