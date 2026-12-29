package app.raccoontail.design

import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.graphics.Color
import app.raccoontail.design.theme.Ochre

private val DarkRoomPaper = Color(0xFFECE2D0)

/**
 * Lo que va escrito en un papel que es claro también con el tema oscuro, como la etiqueta de una
 * caja: siempre en tinta oscura.
 *
 * @param paper recibe el color de ese papel, algo más apagado en oscuro para que no deslumbre.
 */
@Composable
fun LightPaper(isDark: Boolean, content: @Composable (paper: Color) -> Unit) {
    val colors = LightAppColors
    val scheme =
        MaterialTheme.colorScheme.copy(
            onSurface = colors.onPaper,
            onSurfaceVariant = colors.onPaperSoft,
            tertiary = Ochre,
            error = Danger
        )
    MaterialTheme(colorScheme = scheme) {
        CompositionLocalProvider(
            LocalBookColors provides colors,
            LocalContentColor provides colors.onPaper
        ) {
            content(if (isDark) DarkRoomPaper else colors.sheet)
        }
    }
}
