package app.raccoontail.design.theme

import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.graphics.Color

// Cómo se reparten los colores de marca entre los papeles de Material 3:
// - primary: las tapas del libro, el color principal.
// - secondary: el lomo.
// - background y surface: el fondo del tema.
// - onBackground y onSurface (texto): la tinta en claro y el crema en oscuro,
//   igual que el nombre del logo.
// - tertiary: lo que el usuario tiene que comprobar.
// - inverse...: los avisos que aparecen abajo, con los colores al revés que la pantalla.

private val TintaLightColors =
    lightColorScheme(
        primary = TintaCover,
        onPrimary = Paper,
        secondary = TintaSpine,
        onSecondary = Paper,
        secondaryContainer = TintaSecondaryContainer,
        onSecondaryContainer = TintaSpine,
        background = TintaBackground,
        onBackground = TintaInk,
        surface = TintaBackground,
        onSurface = TintaInk,
        surfaceContainer = TintaSurfaceContainer,
        onSurfaceVariant = TintaOnSurfaceVariant,
        outline = TintaOutline,
        tertiary = Ochre,
        // Fondo de las hojas que suben desde abajo.
        surfaceContainerLow = TintaSurfaceContainer,
        surfaceContainerHigh = TintaSurfaceContainer,
        surfaceContainerHighest = TintaSecondaryContainer,
        inverseSurface = TintaInk,
        inverseOnSurface = Paper,
        inversePrimary = TintaSecondaryContainer
    )

private val TintaDarkColors =
    darkColorScheme(
        primary = TintaDarkCover,
        onPrimary = TintaDarkBackground,
        // En oscuro el lomo queda poco legible como texto sobre el fondo: el
        // texto destacado usa las tapas y el lomo pasa a ser fondo de
        // avisos (por ejemplo, el de libros nuevos para revisar).
        secondary = TintaDarkCover,
        onSecondary = TintaDarkBackground,
        secondaryContainer = TintaDarkSpine,
        onSecondaryContainer = Paper,
        background = TintaDarkBackground,
        onBackground = Paper,
        surface = TintaDarkBackground,
        onSurface = Paper,
        surfaceContainer = TintaDarkSurfaceContainer,
        onSurfaceVariant = TintaDarkOnSurfaceVariant,
        outline = TintaDarkOutline,
        tertiary = DarkOchre,
        surfaceContainerLow = TintaDarkSurfaceContainer,
        surfaceContainerHigh = TintaDarkSurfaceContainer,
        surfaceContainerHighest = TintaDarkInk,
        inverseSurface = Paper,
        inverseOnSurface = TintaInk,
        inversePrimary = TintaCover
    )

/** Los colores de la tabla del estante, que Material 3 no tiene. */
data class BoardColors(val top: Color, val edge: Color)

private val LightBoardColors = BoardColors(top = PageBack, edge = BoardEdge)
private val DarkBoardColors = BoardColors(top = DarkBoard, edge = DarkBoardEdge)

/** Los de la tabla según el tema. Los pone [RaccoonTailTheme]. */
val LocalBoardColors = staticCompositionLocalOf { LightBoardColors }

/**
 * Tema visual de la app: tinta claro u oscuro según el modo del celular.
 *
 * No usa los colores dinámicos de Android 12+ (los que salen del fondo de
 * pantalla) para que la app siempre se vea con su marca.
 */
@Composable
fun RaccoonTailTheme(darkTheme: Boolean = isSystemInDarkTheme(), content: @Composable () -> Unit) {
    MaterialTheme(colorScheme = if (darkTheme) TintaDarkColors else TintaLightColors) {
        CompositionLocalProvider(
            LocalBoardColors provides if (darkTheme) DarkBoardColors else LightBoardColors,
            content = content
        )
    }
}
