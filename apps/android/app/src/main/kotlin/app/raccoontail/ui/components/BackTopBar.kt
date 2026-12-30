package app.raccoontail.ui.components

import androidx.compose.foundation.layout.RowScope
import androidx.compose.runtime.Composable
import androidx.compose.ui.text.TextStyle
import app.raccoontail.design.BarTitle
import app.raccoontail.design.BookBar
import app.raccoontail.design.theme.SectionStyle

/**
 * Barra de las pantallas que se abren encima de la principal.
 *
 * @param isScrolled ver [BookBar].
 * @param titleStyle `WorkTitleStyle` si el título es el de una obra.
 */
@Composable
fun BackTopBar(
    title: String,
    onBack: () -> Unit,
    isScrolled: Boolean = false,
    titleStyle: TextStyle = SectionStyle,
    actions: @Composable RowScope.() -> Unit = {}
) = BookBar(
    isScrolled = isScrolled,
    onBack = onBack,
    title = { BarTitle(title, titleStyle) },
    actions = actions
)
