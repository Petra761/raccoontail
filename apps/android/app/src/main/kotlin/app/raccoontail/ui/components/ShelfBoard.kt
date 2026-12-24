package app.raccoontail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.raccoontail.ui.theme.LocalBoardColors

/** La tabla sobre la que están los libros. */
@Composable
fun ShelfBoard(modifier: Modifier = Modifier) {
    val colors = LocalBoardColors.current
    Column(modifier.fillMaxWidth()) {
        Box(Modifier.fillMaxWidth().height(7.dp).background(colors.top))
        Box(Modifier.fillMaxWidth().height(4.dp).background(colors.edge))
    }
}
