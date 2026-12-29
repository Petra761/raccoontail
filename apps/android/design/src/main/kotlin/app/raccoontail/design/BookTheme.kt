package app.raccoontail.design

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.ProvidableCompositionLocal
import androidx.compose.runtime.remember
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color
import app.raccoontail.design.theme.TintaCover
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.BookPalette
import app.raccoontail.domain.bookPalette

/**
 * Los colores de las piezas de libro. Son los de [BookPalette], que explica para qué es cada
 * uno, listos para dibujar.
 *
 * @property notice la banda de los avisos.
 */
@Immutable
data class BookColors(
    val main: Color,
    val onMain: Color,
    val accent: Color,
    val mark: Color,
    val remaining: Color,
    val background: Color,
    val onBackground: Color,
    val onBackgroundSoft: Color,
    val paper: Color,
    val paperStrong: Color,
    val sheet: Color,
    val line: Color,
    val onPaper: Color,
    val onPaperSoft: Color,
    val notice: Color
)

/** Los tonos de la app, para las obras sin color y las pantallas que no son de ninguna. */
internal val LightAppColors =
    BookColors(
        main = TintaCover,
        onMain = Color.White,
        accent = Color(0xFFC5D3EA),
        mark = TintaCover,
        remaining = Color(0xFFC9B594),
        background = Color(0xFFE6ECF4),
        onBackground = TintaInk,
        onBackgroundSoft = Color(0xFF4A5164),
        paper = Color(0xFFF7F2EA),
        paperStrong = Color(0xFFE3D3BE),
        sheet = Color(0xFFFFFDF9),
        line = Color(0xFFBFA988),
        onPaper = TintaInk,
        onPaperSoft = Color(0xFF4A5164),
        notice = TintaInk
    )

internal val DarkAppColors =
    BookColors(
        main = TintaCover,
        onMain = Color.White,
        accent = Color(0xFFC5D3EA),
        // Las tapas aclaradas: tal cual no se distinguen del papel oscuro.
        mark = Color(0xFF7186AC),
        remaining = Color(0xFF56608A),
        background = Color(0xFF141A26),
        onBackground = Color(0xFFF7F2EA),
        onBackgroundSoft = Color(0xFFB4BCCF),
        paper = Color(0xFF232B40),
        paperStrong = Color(0xFF3A4363),
        sheet = Color(0xFF1A2132),
        line = Color(0xFF56608A),
        onPaper = Color(0xFFF7F2EA),
        onPaperSoft = Color(0xFFB4BCCF),
        notice = TintaCover
    )

/** Los colores de las piezas en cada parte de la pantalla. Los pone [BookTheme]. */
val LocalBookColors: ProvidableCompositionLocal<BookColors> =
    staticCompositionLocalOf { LightAppColors }

/** La paleta de un tomo para el tema claro u oscuro del celular. */
@Composable
fun rememberBookPalette(spine: Int?, accent: Int?): BookPalette? {
    val dark = isSystemInDarkTheme()
    return remember(spine, accent, dark) { bookPalette(spine, accent, dark) }
}

/** Colores de la obra en todo [content]; con [palette] en `null`, los de la app. */
@Composable
fun BookTheme(palette: BookPalette?, content: @Composable () -> Unit) {
    val appColors = if (isSystemInDarkTheme()) DarkAppColors else LightAppColors
    val colors = remember(palette, appColors) { palette?.toColors(appColors.notice) ?: appColors }
    // También los de Material, para que lo que quede de él no desentone.
    val scheme =
        MaterialTheme.colorScheme.copy(
            primary = colors.main,
            onPrimary = colors.onMain,
            secondary = colors.mark,
            secondaryContainer = colors.paperStrong,
            onSecondaryContainer = colors.onPaper,
            background = colors.background,
            onBackground = colors.onBackground,
            surface = colors.paper,
            onSurface = colors.onPaper,
            onSurfaceVariant = colors.onPaperSoft,
            surfaceContainerLow = colors.paper,
            surfaceContainer = colors.paper,
            surfaceContainerHigh = colors.paper,
            surfaceContainerHighest = colors.paperStrong,
            outline = colors.line,
            outlineVariant = colors.line
        )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(LocalBookColors provides colors, content = content)
    }
}

private fun BookPalette.toColors(notice: Color) = BookColors(
    main = rgb(main),
    onMain = rgb(onMain),
    accent = rgb(accent),
    mark = rgb(mark),
    remaining = rgb(remaining),
    background = rgb(background),
    onBackground = rgb(onBackground),
    onBackgroundSoft = rgb(onBackgroundSoft),
    paper = rgb(paper),
    paperStrong = rgb(paperStrong),
    sheet = rgb(sheet),
    line = rgb(line),
    onPaper = rgb(onPaper),
    onPaperSoft = rgb(onPaperSoft),
    notice = notice
)
