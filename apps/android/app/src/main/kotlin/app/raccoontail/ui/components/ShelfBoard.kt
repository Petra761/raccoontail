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

private val TopHeight = 7.dp
private val EdgeHeight = 4.dp

/** La tabla sobre la que están los libros. */
@Composable
fun ShelfBoard(modifier: Modifier = Modifier) {
    val colors = LocalBoardColors.current
    Spacer(
        modifier.fillMaxWidth().height(TopHeight + EdgeHeight).drawBehind {
            drawRect(colors.edge)
            drawRect(colors.top, size = Size(size.width, TopHeight.toPx()))
        }
    )
}
