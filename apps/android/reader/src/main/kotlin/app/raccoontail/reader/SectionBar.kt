package app.raccoontail.reader

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.horizontalDrag
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.layout
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.progressBarRangeInfo
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.setProgress
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.Obi
import app.raccoontail.design.PaperShape

/** Espacio a los lados de la barra. También se toca: lleva al principio y al final. */
private val BarMargin = 24.dp

/** Lo que mide la porción más pequeña que se distingue. */
private val SmallestSegment = 6.dp

private val SegmentGap = 3.dp

/**
 * Avance del libro, en porciones: cada una es un capítulo y ocupa lo que él ocupa en el libro. La
 * actual es más alta.
 *
 * @param progress punto que se señala, de 0 a 1.
 * @param onDrag el dedo pasa por ese punto. Es `null` si el gesto se interrumpe.
 * @param onSeek se soltó el dedo ahí.
 */
@Composable
internal fun SectionBar(
    progress: Float,
    sections: List<BookSection>,
    onDrag: (Float?) -> Unit,
    onSeek: (Float) -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBookColors.current
    val currentOnDrag by rememberUpdatedState(onDrag)
    val currentOnSeek by rememberUpdatedState(onSeek)
    val name = stringResource(R.string.reader_progress)
    val value = listOfNotNull(sections.titleAt(progress), formatPercent(progress)).joinToString()

    BoxWithConstraints(
        modifier
            .fillMaxWidth()
            .height(48.dp)
            .pointerInput(Unit) {
                val margin = BarMargin.toPx()

                fun pointAt(x: Float) = ((x - margin) / (size.width - 2 * margin)).coerceIn(0f, 1f)
                awaitEachGesture {
                    val down = awaitFirstDown()
                    var point = pointAt(down.position.x)
                    currentOnDrag(point)
                    val isReleased =
                        horizontalDrag(down.id) { change ->
                            point = pointAt(change.position.x)
                            currentOnDrag(point)
                            change.consume()
                        }
                    if (isReleased) currentOnSeek(point) else currentOnDrag(null)
                }
            }.semantics {
                contentDescription = name
                stateDescription = value
                // Con 99 pasos, TalkBack sube y baja de uno en uno por ciento.
                progressBarRangeInfo = ProgressBarRangeInfo(progress, 0f..1f, steps = 99)
                setProgress { target ->
                    currentOnSeek(target.coerceIn(0f, 1f))
                    true
                }
            }.padding(horizontal = BarMargin)
    ) {
        val smallest = (SmallestSegment + SegmentGap) / maxWidth
        val segments = remember(sections, smallest) { segments(sections, smallest) }
        Canvas(Modifier.fillMaxWidth().height(48.dp)) {
            drawSegments(segments, progress, filled = colors.mark, empty = colors.remaining)
            drawHandle(progress, colors.onPaper, edge = colors.paper)
        }
    }
}

private fun DrawScope.drawSegments(
    segments: List<ClosedFloatingPointRange<Float>>,
    progress: Float,
    filled: Color,
    empty: Color
) {
    val gap = SegmentGap.toPx()
    val corner = CornerRadius(3.dp.toPx())
    val current = segments.indexOfLast { it.start <= progress }
    val reached = size.width * progress
    segments.forEachIndexed { index, segment ->
        val height = (if (index == current) 20.dp else 10.dp).toPx()
        // La separación va dentro, a la derecha: así cada porción empieza en su sitio.
        val isLast = index == segments.lastIndex
        val start = segment.start * size.width
        val width = segment.endInclusive * size.width - start - if (isLast) 0f else gap
        val topLeft = Offset(start, center.y - height / 2)
        val shape = Size(width, height)
        clipRect(left = reached) { drawRoundRect(empty, topLeft, shape, corner) }
        clipRect(right = reached) { drawRoundRect(filled, topLeft, shape, corner) }
    }
}

private fun DrawScope.drawHandle(progress: Float, color: Color, edge: Color) {
    val border = 2.dp.toPx()
    val outer = Size(12.dp.toPx(), 32.dp.toPx())
    val inner = Size(outer.width - 2 * border, outer.height - 2 * border)
    val middle = Offset(size.width * progress, center.y)
    val corner = 6.dp.toPx()
    drawRoundRect(
        color = edge,
        topLeft = middle - Offset(outer.width / 2, outer.height / 2),
        size = outer,
        cornerRadius = CornerRadius(corner)
    )
    drawRoundRect(
        color = color,
        topLeft = middle - Offset(inner.width / 2, inner.height / 2),
        size = inner,
        cornerRadius = CornerRadius(corner - border)
    )
}

/** Globo con el punto al que se saltaría. Va encima de la barra, sin ocupar sitio en ella. */
@Composable
internal fun SeekBalloon(progress: Float, sections: List<BookSection>) {
    val title = sections.titleAt(progress)
    Obi(
        modifier =
            Modifier
                .layout { measurable, constraints ->
                    val balloon = measurable.measure(constraints.copy(minWidth = 0, minHeight = 0))
                    layout(constraints.maxWidth, 0) {
                        val margin = BarMargin.roundToPx()
                        val finger = margin + (constraints.maxWidth - 2 * margin) * progress
                        val last = (constraints.maxWidth - balloon.width - margin / 2)
                        val x = (finger - balloon.width / 2).toInt()
                        balloon.place(
                            x = x.coerceIn(margin / 2, maxOf(margin / 2, last)),
                            y = -balloon.height - 8.dp.roundToPx()
                        )
                    }
                }.widthIn(min = 132.dp, max = 240.dp)
                .shadow(6.dp, PaperShape)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 14.dp, vertical = 9.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (title != null) {
                Text(
                    text = title,
                    style = LabelStyle.copy(fontSize = 15.sp),
                    textAlign = TextAlign.Center,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
            }
            Text(
                text = formatPercent(progress),
                style = NumberStyle.copy(fontSize = 24.sp, lineHeight = 32.sp)
            )
        }
    }
}
