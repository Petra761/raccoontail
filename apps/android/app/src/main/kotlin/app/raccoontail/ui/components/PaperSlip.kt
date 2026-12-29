package app.raccoontail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperShape

/** Un papelito con los datos de un archivo y una marca de color a la izquierda. */
@Composable
fun PaperSlip(
    modifier: Modifier = Modifier,
    mark: Color = LocalBookColors.current.mark,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalBookColors.current
    Column(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(PaperShape)
                .background(colors.sheet)
                .border(1.dp, colors.line, PaperShape)
                .drawBehind { drawRect(mark, size = Size(6.dp.toPx(), size.height)) }
                .padding(start = 18.dp, top = 10.dp, end = 12.dp, bottom = 10.dp),
        content = content
    )
}
