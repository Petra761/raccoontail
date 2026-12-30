package app.raccoontail.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Una casilla con su texto. Se toca la fila entera. */
@Composable
fun PaperCheck(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBookColors.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(PaperShape)
                .toggleable(checked, role = Role.Checkbox, onValueChange = onCheckedChange)
                .heightIn(min = 48.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Canvas(Modifier.size(24.dp)) {
            val corner = CornerRadius(3.dp.toPx())
            if (!checked) {
                val line = 2.dp.toPx()
                drawRoundRect(
                    color = colors.onPaper,
                    topLeft = Offset(line / 2, line / 2),
                    size = Size(size.width - line, size.height - line),
                    cornerRadius = corner,
                    style = Stroke(line)
                )
                return@Canvas
            }
            drawRoundRect(colors.main, cornerRadius = corner)
            val mark =
                Path().apply {
                    moveTo(size.width * 0.26f, size.height * 0.52f)
                    lineTo(size.width * 0.43f, size.height * 0.69f)
                    lineTo(size.width * 0.75f, size.height * 0.33f)
                }
            drawPath(mark, colors.onMain, style = Stroke(2.5.dp.toPx(), cap = StrokeCap.Round))
        }
        Text(text, style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp))
    }
}

@PiecePreviews
@Composable
private fun PaperCheckPreview() = PiecePreview {
    PaperCheck("Usar también sus ajustes", checked = true, onCheckedChange = {})
    PaperCheck("Usar también sus ajustes", checked = false, onCheckedChange = {})
}
