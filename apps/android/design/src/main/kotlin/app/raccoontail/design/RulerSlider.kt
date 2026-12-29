package app.raccoontail.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.DisplayFont
import kotlin.math.abs
import kotlin.math.roundToInt

private val ValueStyle = TextStyle(fontFamily = DisplayFont, fontSize = 15.sp, lineHeight = 20.sp)

/** Espacio a los lados de la primera y la última marca. */
private val RulerPadding = 6.dp

/**
 * Una regla con marcas: se elige una tocando, arrastrando o con los botones de los lados.
 *
 * @param steps los valores posibles, de menor a mayor.
 * @param value el elegido. Con `null` la regla no señala ninguno.
 * @param whenUnset por dónde se empieza si no hay ninguno elegido.
 * @param less dibujo del botón que baja un paso, y [more], del que lo sube.
 */
@Composable
fun RulerSlider(
    label: String,
    valueText: String,
    steps: List<Float>,
    value: Float?,
    onChange: (Float) -> Unit,
    less: @Composable () -> Unit,
    more: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    whenUnset: Float = steps.first()
) {
    val current = steps.closestTo(value ?: whenUnset)

    fun choose(index: Int) {
        val step = steps[index.coerceIn(steps.indices)]
        if (step != value) onChange(step)
    }

    /** Sin nada elegido, el primer toque pone el valor inicial. */
    fun move(by: Int) = choose(if (value == null) current else current + by)

    val lowerLabel = label.replaceFirstChar { it.lowercase(LocalConfiguration.current.locales[0]) }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton(stringResource(R.string.design_less, lowerLabel), { move(-1) }, less)
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .rulerGestures(steps.size) { index -> choose(index) }
                    .semantics(mergeDescendants = true) {
                        contentDescription = label
                        stateDescription = valueText
                        progressBarRangeInfo =
                            ProgressBarRangeInfo(
                                current = current.toFloat(),
                                range = 0f..steps.lastIndex.toFloat(),
                                steps = steps.size - 2
                            )
                        setProgress { target ->
                            // TalkBack puede pedir menos de un paso: aun así, se mueve uno.
                            val rounded = target.roundToInt()
                            when {
                                rounded != current -> choose(rounded)
                                target > current -> move(1)
                                target < current -> move(-1)
                            }
                            true
                        }
                    }
        ) {
            // FlowRow: con letra grande, el valor pasa a otra línea en vez de partir el nombre.
            FlowRow(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                itemVerticalAlignment = Alignment.CenterVertically
            ) {
                Text(text = label, style = LabelStyle)
                Text(text = valueText, style = ValueStyle)
            }
            Ticks(count = steps.size, chosen = if (value == null) null else current)
        }
        StepButton(stringResource(R.string.design_more, lowerLabel), { move(1) }, more)
    }
}

/** Las marcas de la regla. La elegida es más alta y del color de la obra. */
@Composable
private fun Ticks(count: Int, chosen: Int?) {
    val colors = LocalBookColors.current
    Canvas(Modifier.fillMaxWidth().height(24.dp)) {
        val base = 18.dp.toPx()
        val line = 2.dp.toPx()
        drawRect(colors.onPaper, topLeft = Offset(0f, base - line), size = Size(size.width, line))
        val padding = RulerPadding.toPx()
        for (index in 0 until count) {
            val isChosen = index == chosen
            val tick = if (isChosen) Size(5.dp.toPx(), 14.dp.toPx()) else Size(line, 7.dp.toPx())
            val x = padding + (size.width - 2 * padding) * index / (count - 1)
            drawRect(
                color = if (isChosen) colors.mark else colors.onPaperSoft,
                topLeft = Offset(x - tick.width / 2, base - line - tick.height),
                size = tick
            )
        }
    }
}

@Composable
private fun StepButton(description: String, onClick: () -> Unit, icon: @Composable () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(48.dp)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        icon()
    }
}

/** Avisa de la marca más cercana al dedo, al tocar y mientras se arrastra. */
@Composable
private fun Modifier.rulerGestures(count: Int, onIndex: (Int) -> Unit): Modifier {
    val currentOnIndex by rememberUpdatedState(onIndex)

    fun indexAt(x: Float, width: Int, padding: Float): Int {
        val part = ((x - padding) / (width - 2 * padding)).coerceIn(0f, 1f)
        return (part * (count - 1)).roundToInt()
    }
    return this
        .pointerInput(count) {
            detectTapGestures {
                currentOnIndex(indexAt(it.x, size.width, RulerPadding.toPx()))
            }
        }.pointerInput(count) {
            detectHorizontalDragGestures { change, _ ->
                change.consume()
                currentOnIndex(indexAt(change.position.x, size.width, RulerPadding.toPx()))
            }
        }
}

private fun List<Float>.closestTo(value: Float): Int =
    indices.minBy { index -> abs(this[index] - value) }

@PiecePreviews
@Composable
private fun RulerSliderPreview() = PiecePreview {
    RulerSlider("Tamaño", "100 %", List(14) { 70f + it * 10 }, 100f, {}, less = {}, more = {})
    RulerSlider("Interlineado", "Original", List(9) { 1.2f + it / 10f }, null, {}, {}, {})
}
