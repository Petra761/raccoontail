package app.raccoontail.ui.components

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.unit.dp
import app.raccoontail.design.theme.LocalBoardColors

/** La tabla sobre la que están los libros. Con [isThick], para los que se ven grandes. */
@Composable
fun ShelfBoard(modifier: Modifier = Modifier, isThick: Boolean = false) {
    val topHeight = if (isThick) 12.dp else 7.dp
    val edgeHeight = if (isThick) 5.dp else 4.dp
    val colors = LocalBoardColors.current
    Spacer(
        modifier.fillMaxWidth().height(topHeight + edgeHeight).drawBehind {
            drawRect(colors.edge)
            drawRect(colors.top, size = Size(size.width, topHeight.toPx()))
        }
    )
}
