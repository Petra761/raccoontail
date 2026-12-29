package app.raccoontail.design

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.design.theme.RaccoonTailTheme

/** Cómo se ve cada pieza en claro, en oscuro y con la letra al 200 %. */
@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra al 200 %", locale = "es", fontScale = 2f)
internal annotation class PiecePreviews

/** Papel teñido con los colores de una portada de ejemplo. */
@Composable
internal fun PiecePreview(content: @Composable ColumnScope.() -> Unit) = RaccoonTailTheme {
    BookTheme(rememberBookPalette(spine = 0xB8436A, accent = 0xF4B942)) {
        Column(
            modifier =
                Modifier
                    .background(LocalBookColors.current.paper)
                    .padding(16.dp)
                    .width(360.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            content = content
        )
    }
}
