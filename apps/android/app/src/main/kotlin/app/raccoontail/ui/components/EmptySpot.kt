package app.raccoontail.ui.components

import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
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
