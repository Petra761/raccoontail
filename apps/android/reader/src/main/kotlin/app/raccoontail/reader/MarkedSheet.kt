package app.raccoontail.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.unit.dp
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperShape
import app.raccoontail.design.RibbonMark

/** Dibujo de una hoja escrita con la cinta puesta: lo que se verá al marcar una página. */
@Composable
internal fun MarkedSheet(modifier: Modifier = Modifier) {
    val colors = LocalBookColors.current
    Box(modifier.padding(top = 8.dp).size(width = 132.dp, height = 168.dp)) {
        Box(
            Modifier
                .fillMaxSize()
                .shadow(4.dp, PaperShape)
                .background(colors.sheet, PaperShape)
                .border(1.dp, colors.line, PaperShape)
        )
        Canvas(Modifier.fillMaxSize().padding(horizontal = 20.dp, vertical = 34.dp)) {
            val lines = 9
            repeat(lines) { line ->
                val y = size.height * line / (lines - 1)
                drawLine(colors.line, Offset(0f, y), Offset(size.width, y), 3.dp.toPx())
            }
        }
        RibbonMark(
            height = 76.dp,
            modifier = Modifier.align(Alignment.TopEnd).offset(x = (-18).dp, y = (-8).dp)
        )
    }
}
