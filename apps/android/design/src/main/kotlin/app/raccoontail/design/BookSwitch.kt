package app.raccoontail.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

private val SwitchShape = RoundedCornerShape(4.dp)

/**
 * Lo que se enciende y se apaga. El interruptor es una faja que entra en su sitio al
 * encenderse, así que se distingue sin depender del color.
 *
 * @param icon un dibujo delante del nombre.
 */
@Composable
fun BookSwitch(
    text: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
    icon: (@Composable () -> Unit)? = null
) {
    val colors = LocalBookColors.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(PaperShape)
                .background(colors.sheet)
                .border(1.dp, colors.line, PaperShape)
                .toggleable(checked, role = Role.Switch, onValueChange = onCheckedChange)
                .heightIn(min = 56.dp)
                .padding(horizontal = 12.dp, vertical = 6.dp),
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        icon?.invoke()
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = colors.onPaper,
            style = LabelStyle.copy(fontSize = 15.sp)
        )
        SlidingBand(checked, colors)
    }
}

/** La faja entra desde la izquierda, detrás del tirador. */
@Composable
private fun SlidingBand(checked: Boolean, colors: BookColors) {
    val position by animateFloatAsState(if (checked) 1f else 0f, label = "faja")
    Canvas(
        Modifier
            .size(width = 56.dp, height = 30.dp)
            .clip(SwitchShape)
            .background(colors.paper)
            .border(2.dp, colors.onPaper, SwitchShape)
    ) {
        val border = 2.dp.toPx()
        val handle = 22.dp.toPx()
        val left = border + (size.width - 2 * border - handle) * position
        translate(left = left - size.width) { drawObi(colors.main, colors.accent) }
        drawHandle(colors, left, handle)
    }
}

/** El tirador, con tres rayas como las hojas de un libro. */
private fun DrawScope.drawHandle(colors: BookColors, left: Float, width: Float) {
    val border = 2.dp.toPx()
    val inner = Size(width, size.height - 2 * border)
    drawRect(colors.onPaper, Offset(left - border, border), Size(width + 2 * border, inner.height))
    drawRect(colors.sheet, Offset(left, border), inner)
    val line = Size(1.5.dp.toPx(), 10.dp.toPx())
    val gap = 3.2.dp.toPx()
    val middle = left + width / 2
    for (step in -1..1) {
        val x = middle + step * gap - line.width / 2
        drawRect(colors.onPaper, Offset(x, (size.height - line.height) / 2), line)
    }
}

@PiecePreviews
@Composable
private fun BookSwitchPreview() = PiecePreview {
    BookSwitch("Lomos en los leídos", checked = true, onCheckedChange = {})
    BookSwitch("Solo favoritos", checked = false, onCheckedChange = {})
}
