package app.raccoontail.design

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** El hueco de un libro que no está: su contorno a trazos, abierto por abajo, en la tabla. */
fun Modifier.emptySpot(color: Color, width: Dp = 3.dp) = drawBehind {
    val stroke = width.toPx()
    val side = stroke / 2
    val outline =
        Path().apply {
            moveTo(side, size.height)
            lineTo(side, side)
            lineTo(size.width - side, side)
            lineTo(size.width - side, size.height)
        }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(stroke * 2.7f, stroke * 1.7f))
    drawPath(outline, color, style = Stroke(stroke, pathEffect = dashes))
}

/** Un borde a trazos por los cuatro lados: algo que falta o que se puede poner. */
fun Modifier.dashedBorder(color: Color, width: Dp = 2.dp) = drawWithContent {
    drawContent()
    val stroke = width.toPx()
    val dashes = PathEffect.dashPathEffect(floatArrayOf(stroke * 2.7f, stroke * 1.7f))
    drawRoundRect(
        color = color,
        topLeft = Offset(stroke / 2, stroke / 2),
        size = Size(size.width - stroke, size.height - stroke),
        cornerRadius = CornerRadius(3.dp.toPx()),
        style = Stroke(stroke, pathEffect = dashes)
    )
}
