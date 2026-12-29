package app.raccoontail.design

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Placeable
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp

/**
 * Botones del mismo ancho, uno al lado del otro. Los que no caben enteros, como pasa con la letra
 * grande, bajan a otra línea: ninguna palabra se parte.
 */
@Composable
fun ButtonRow(modifier: Modifier = Modifier, buttons: @Composable () -> Unit) {
    Layout(buttons, modifier) { measurables, constraints ->
        val gap = 8.dp.roundToPx()
        val width = constraints.maxWidth

        fun buttonWidth(count: Int) = (width - gap * (count - 1)) / count

        val widest = measurables.maxOfOrNull { it.maxIntrinsicWidth(Constraints.Infinity) } ?: 0
        val perLine =
            (measurables.size downTo 1).firstOrNull { buttonWidth(it) >= widest } ?: 1
        val lines: List<List<Placeable>> =
            measurables.chunked(perLine).map { line ->
                val each = buttonWidth(line.size)
                // En una misma línea, todos tan altos como el más alto.
                val height = line.maxOf { it.minIntrinsicHeight(each) }
                line.map { it.measure(Constraints(each, each, height, Constraints.Infinity)) }
            }
        val heights = lines.map { line -> line.maxOf { it.height } }

        layout(width, heights.sum() + gap * (lines.size - 1).coerceAtLeast(0)) {
            var top = 0
            lines.forEachIndexed { index, line ->
                line.forEachIndexed { place, button ->
                    button.placeRelative(place * (buttonWidth(line.size) + gap), top)
                }
                top += heights[index] + gap
            }
        }
    }
}
