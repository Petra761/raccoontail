package app.raccoontail.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.toggleable
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Ancho de la cinta en la barra del lector. */
val RibbonWidth = 26.dp

/** Lo que sube el corte del final, en forma de cola de golondrina. */
private val Notch = 11.dp

/**
 * Marcador de la página. Sin marcar se ve el contorno de la cinta; marcada, la cinta la dibuja
 * el lector con [RibbonMark], porque cuelga por fuera de la barra.
 */
@Composable
fun Ribbon(marked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier) {
    val description = stringResource(R.string.design_ribbon)
    val color = LocalBookColors.current.onPaper
    Box(
        modifier =
            modifier
                .size(width = 48.dp, height = 76.dp)
                .toggleable(value = marked, role = Role.Checkbox) { onToggle() }
                .semantics { contentDescription = description },
        contentAlignment = Alignment.TopCenter
    ) {
        if (!marked) {
            Canvas(Modifier.size(width = RibbonWidth, height = 58.dp)) {
                val line = Stroke(width = 2.4.dp.toPx(), join = StrokeJoin.Round)
                val side = 2.dp.toPx()
                val bottom = size.height - 4.dp.toPx()
                val outline =
                    Path().apply {
                        moveTo(side, 0f)
                        lineTo(side, bottom)
                        lineTo(size.width / 2, bottom - 10.dp.toPx())
                        lineTo(size.width - side, bottom)
                        lineTo(size.width - side, 0f)
                    }
                drawPath(outline, color, style = line)
            }
        }
    }
}

/** La cinta con el color de la obra. Es un adorno: TalkBack lee el botón [Ribbon]. */
@Composable
fun RibbonMark(
    height: Dp,
    modifier: Modifier = Modifier,
    width: Dp = RibbonWidth,
    color: Color = LocalBookColors.current.mark
) {
    Canvas(modifier.width(width).height(height)) {
        val shape =
            Path().apply {
                lineTo(size.width, 0f)
                lineTo(size.width, size.height)
                lineTo(size.width / 2, size.height - Notch.toPx() * (width / RibbonWidth))
                lineTo(0f, size.height)
                close()
            }
        clipPath(shape) {
            drawRect(color)
            // Los bordes, algo más oscuros, le dan grosor.
            val edge = Size(3.dp.toPx(), size.height)
            val shade = Color.Black.copy(alpha = 0.14f)
            drawRect(shade, size = edge)
            drawRect(shade, topLeft = center.copy(x = size.width - edge.width, y = 0f), size = edge)
        }
    }
}

@PiecePreviews
@Composable
private fun RibbonPreview() = PiecePreview {
    Ribbon(marked = false, onToggle = {})
    RibbonMark(height = 78.dp)
}
