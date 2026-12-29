package app.raccoontail.design

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.DisplayFont
import kotlin.math.abs
import kotlin.math.exp
import kotlin.math.roundToInt
import kotlinx.coroutines.launch

private val ValueStyle = TextStyle(fontFamily = DisplayFont, fontSize = 15.sp, lineHeight = 20.sp)

private val TagStyle = TextStyle(fontFamily = DisplayFont, fontSize = 20.sp, lineHeight = 26.sp)

/** Espacio a los lados de la primera y la última marca: cabe media ficha. */
private val RulerPadding = 14.dp

/** Tamaño de la ficha, y lo que crece mientras se arrastra. */
private val TokenSize = DpSize(24.dp, 27.dp)
private val TokenGrowth = DpSize(4.dp, 5.dp)

/** La ficha llega a su marca y se asienta con un pequeño rebote. */
private val TokenSpring = spring<Float>(dampingRatio = 0.7f, stiffness = 500f)

/**
 * Una regla con marcas: se elige una tocando, arrastrando o con los botones de los lados. La ficha
 * sigue al dedo; mientras tanto, una etiqueta encima dice el valor, porque el dedo tapa la regla.
 *
 * @param steps los valores posibles, de menor a mayor.
 * @param value el elegido. Con `null` la regla no señala ninguno.
 * @param onDragChange avisa con `true` al empezar a arrastrar y con `false` al soltar.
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
    onDragChange: (Boolean) -> Unit = {},
    whenUnset: Float = steps.first()
) {
    val current = steps.closestTo(value ?: whenUnset)
    val scope = rememberCoroutineScope()
    val haptics = LocalHapticFeedback.current

    // Dónde está la ficha, contando en marcas. Entre dos marcas mientras sigue al dedo.
    val position = remember { Animatable(current.toFloat()) }
    var isDragging by remember { mutableStateOf(false) }
    // Desde qué marca se empezó a arrastrar: ahí queda su silueta.
    var startedAt by remember { mutableStateOf<Int?>(null) }
    // De 0 a 1, cuánto se ha levantado la ficha.
    val lift = animateFloatAsState(if (isDragging) 1f else 0f)
    LaunchedEffect(current, isDragging) {
        if (!isDragging) position.animateTo(current.toFloat(), TokenSpring)
    }

    fun choose(index: Int) {
        val step = steps[index.coerceIn(steps.indices)]
        if (step != value) onChange(step)
    }

    /** Sin nada elegido, el primer toque pone el valor inicial. */
    fun move(by: Int) = choose(if (value == null) current else current + by)

    fun setDragging(dragging: Boolean) {
        if (dragging) startedAt = if (value == null) null else current
        isDragging = dragging
        onDragChange(dragging)
    }

    fun follow(finger: Float) {
        scope.launch { position.snapTo(finger) }
        val nearest = finger.roundToInt()
        if (steps[nearest] == value) return
        haptics.performHapticFeedback(HapticFeedbackType.SegmentTick)
        choose(nearest)
    }

    val lowerLabel = label.replaceFirstChar { it.lowercase(LocalConfiguration.current.locales[0]) }
    Row(modifier = modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
        StepButton(stringResource(R.string.design_less, lowerLabel), { move(-1) }, less)
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .rulerGestures(
                        count = steps.size,
                        onTap = { choose(it.roundToInt()) },
                        // Con lambdas y no con `::follow`: dos referencias a la misma función son
                        // iguales para Compose, que se quedaría con la primera y sus datos viejos.
                        onDragChange = { setDragging(it) },
                        onDrag = { follow(it) }
                    )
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
            Column {
                // FlowRow: con letra grande, el valor pasa a otra línea en vez de partir el nombre.
                FlowRow(
                    modifier = Modifier.fillMaxWidth().padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.SpaceBetween,
                    itemVerticalAlignment = Alignment.CenterVertically
                ) {
                    Text(text = label, style = LabelStyle)
                    Text(
                        text = valueText,
                        style = ValueStyle,
                        // Al arrastrar lo dice la etiqueta.
                        modifier = Modifier.graphicsLayer { alpha = 1f - lift.value }
                    )
                }
                Ticks(
                    count = steps.size,
                    isSet = value != null || isDragging,
                    startedAt = startedAt,
                    position = position::value,
                    lift = lift::value
                )
            }
            ValueTag(valueText, steps.size, position::value, lift::value)
        }
        StepButton(stringResource(R.string.design_more, lowerLabel), { move(1) }, more)
    }
}

/**
 * Las marcas de la regla y la ficha que señala la elegida. Lo recorrido va del color de la obra,
 * para que la vista llegue hasta la ficha.
 *
 * @param isSet hay un valor elegido. Si no, la ficha va vacía.
 */
@Composable
private fun Ticks(
    count: Int,
    isSet: Boolean,
    startedAt: Int?,
    position: () -> Float,
    lift: () -> Float
) {
    val colors = LocalBookColors.current
    Canvas(Modifier.fillMaxWidth().height(32.dp)) {
        val line = 2.dp.toPx()
        val bottom = size.height - line
        drawRect(
            color = colors.onPaper,
            topLeft = Offset(0f, bottom),
            size = Size(size.width, line)
        )
        for (index in 0 until count) {
            // Las marcas cercanas al dedo se estiran.
            val distance = index - position()
            val nearness = exp(-distance * distance / 1.6f) * lift()
            val height = (7 + 9 * nearness).dp.toPx()
            drawRect(
                color = colors.onPaperSoft,
                topLeft = Offset(tickX(index.toFloat(), count) - line / 2, bottom - height),
                size = Size(line, height)
            )
        }
        val x = tickX(position(), count)
        if (isSet) {
            val covered = 4.dp.toPx()
            drawRect(
                color = colors.mark,
                topLeft = Offset(0f, size.height - covered),
                size = Size(x, covered)
            )
        }
        if (startedAt != null && lift() > 0f) {
            val dashes = PathEffect.dashPathEffect(floatArrayOf(3.dp.toPx(), 2.5.dp.toPx()))
            drawPath(
                path = tokenPath(tickX(startedAt.toFloat(), count), bottom, lift = 0f),
                color = colors.mark,
                alpha = 0.8f * lift(),
                style = Stroke(TokenEdge.toPx(), pathEffect = dashes)
            )
        }
        drawToken(
            x = x,
            bottom = bottom,
            lift = lift(),
            fill = if (isSet) colors.mark else colors.paper,
            // El filo la separa del papel aunque la portada dé un color parecido.
            edge = colors.onPaper,
            grip = if (isSet) colors.paper else colors.onPaper
        )
    }
}

private val TokenEdge = 1.75.dp

/** Dónde cae una marca en una regla de [count]. Vale también entre dos. */
private fun DrawScope.tickX(position: Float, count: Int): Float =
    tickX(position, count, size.width, RulerPadding.toPx())

private fun tickX(position: Float, count: Int, width: Float, padding: Float): Float =
    padding + (width - 2 * padding) * position / (count - 1)

/** La ficha: una etiqueta con la punta sobre la marca. */
private fun DrawScope.drawToken(
    x: Float,
    bottom: Float,
    lift: Float,
    fill: Color,
    edge: Color,
    grip: Color
) {
    val path = tokenPath(x, bottom, lift)
    drawPath(path, fill)
    drawPath(path, edge, style = Stroke(TokenEdge.toPx()))
    val top = path.getBounds().top
    for (offset in listOf(-4, 0, 4)) {
        drawRect(
            color = grip,
            topLeft = Offset(x + offset.dp.toPx() - 0.75.dp.toPx(), top + 6.dp.toPx()),
            size = Size(1.5.dp.toPx(), 9.dp.toPx())
        )
    }
}

private fun DrawScope.tokenPath(x: Float, bottom: Float, lift: Float): Path {
    val half = (TokenSize.width + TokenGrowth.width * lift).toPx() / 2
    val top = bottom - (TokenSize.height + TokenGrowth.height * lift).toPx()
    val shoulder = bottom - half * 0.84f
    val corner = 4.dp.toPx()
    return Path().apply {
        moveTo(x, bottom)
        lineTo(x - half, shoulder)
        lineTo(x - half, top + corner)
        quadraticTo(x - half, top, x - half + corner, top)
        lineTo(x + half - corner, top)
        quadraticTo(x + half, top, x + half, top + corner)
        lineTo(x + half, shoulder)
        close()
    }
}

/** El valor, en una faja encima del dedo. TalkBack ya lo lee en la regla. */
@Composable
private fun ValueTag(text: String, count: Int, position: () -> Float, lift: () -> Float) {
    val colors = LocalBookColors.current
    Text(
        text = text,
        style = TagStyle,
        color = colors.onMain,
        maxLines = 1,
        modifier =
            Modifier
                // No ocupa sitio: flota encima de la regla y la sigue.
                .layout { measurable, constraints ->
                    val tag = measurable.measure(Constraints())
                    val width = constraints.maxWidth
                    val center = tickX(position(), count, width.toFloat(), RulerPadding.toPx())
                    val overhang = 36.dp.roundToPx()
                    val x =
                        (center.roundToInt() - tag.width / 2)
                            .coerceIn(-overhang, maxOf(-overhang, width + overhang - tag.width))
                    layout(0, 0) { tag.place(x, -tag.height - 6.dp.roundToPx()) }
                }.graphicsLayer {
                    alpha = lift()
                    scaleX = 0.7f + 0.3f * lift()
                    scaleY = scaleX
                    transformOrigin = TransformOrigin(0.5f, 1f)
                }.clearAndSetSemantics {}
                .clip(PaperShape)
                .obi(colors.main, colors.accent)
                .padding(horizontal = 14.dp, vertical = 9.dp)
    )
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

/** Avisa de por dónde va el dedo, contando en marcas, al tocar y mientras se arrastra. */
@Composable
private fun Modifier.rulerGestures(
    count: Int,
    onTap: (Float) -> Unit,
    onDragChange: (Boolean) -> Unit,
    onDrag: (Float) -> Unit
): Modifier {
    val currentOnTap by rememberUpdatedState(onTap)
    val currentOnDragChange by rememberUpdatedState(onDragChange)
    val currentOnDrag by rememberUpdatedState(onDrag)

    fun positionAt(x: Float, width: Int, padding: Float): Float =
        ((x - padding) / (width - 2 * padding)).coerceIn(0f, 1f) * (count - 1)
    return this
        .pointerInput(count) {
            detectTapGestures {
                currentOnTap(positionAt(it.x, size.width, RulerPadding.toPx()))
            }
        }.pointerInput(count) {
            detectHorizontalDragGestures(
                onDragStart = { currentOnDragChange(true) },
                onDragEnd = { currentOnDragChange(false) },
                onDragCancel = { currentOnDragChange(false) }
            ) { change, _ ->
                change.consume()
                currentOnDrag(positionAt(change.position.x, size.width, RulerPadding.toPx()))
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
