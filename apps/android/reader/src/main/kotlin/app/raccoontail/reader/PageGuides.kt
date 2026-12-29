package app.raccoontail.reader

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.unit.dp
import app.raccoontail.design.LocalBookColors

/** Lo que miden las tres reglas de la hoja de apariencia. */
internal enum class TextMeasure { SIZE, LINES, MARGINS }

/** Qué se está cambiando con una regla, y si el dedo sigue en ella. */
internal data class Measuring(val what: TextMeasure, val isDragging: Boolean)

/** Lo que tardan las guías en ir de una medida a otra: lo mismo que la página. */
private const val GLIDE = 180

/**
 * Señala sobre la página lo que cambia una regla: la altura de la letra, los renglones o los
 * márgenes. Con [what] en `null` se desvanece.
 */
@Composable
internal fun PageGuides(what: TextMeasure?, measure: PageMeasure?, modifier: Modifier = Modifier) {
    // Al soltar, las guías siguen dibujadas mientras se van.
    var shown by remember { mutableStateOf(what) }
    val visibility = animateFloatAsState(
        if (what ==
            null
        ) {
            0f
        } else {
            1f
        },
        tween(if (what == null) 450 else 120)
    )
    var from by remember { mutableStateOf(measure) }
    var to by remember { mutableStateOf(measure) }
    val glide = remember { Animatable(1f) }

    LaunchedEffect(what, measure) {
        if (what == null || measure == null) return@LaunchedEffect
        val start = from
        val end = to
        // Las que acaban de salir aparecen ya en su sitio. Las demás siguen desde donde estén.
        val isNew = what != shown || visibility.value == 0f || start == null || end == null
        from = if (isNew) measure else measureBetween(start, end, glide.value)
        to = measure
        shown = what
        glide.snapTo(if (isNew) 1f else 0f)
        glide.animateTo(1f, tween(GLIDE))
    }

    val color = LocalBookColors.current.mark
    Canvas(modifier.graphicsLayer { alpha = visibility.value }) {
        val now = measureBetween(from ?: return@Canvas, to ?: return@Canvas, glide.value)
        when (shown) {
            TextMeasure.SIZE -> drawLetterHeight(now, color)
            TextMeasure.LINES -> drawLines(now, color)
            TextMeasure.MARGINS -> drawMargins(now, color)
            null -> Unit
        }
    }
}

/** Una franja del alto de una mayúscula, en la primera línea del párrafo. */
private fun DrawScope.drawLetterHeight(page: PageMeasure, color: Color) {
    val top = page.letterTop.dp.toPx()
    val height = page.letterBottom.dp.toPx() - top
    drawRect(color, Offset(0f, top), Size(size.width, height), alpha = 0.16f)
}

/** Los renglones de un cuaderno, un poco por debajo de las letras. */
private fun DrawScope.drawLines(page: PageMeasure, color: Color) {
    for (line in page.lines) {
        val y = (line + 3).dp.toPx()
        drawRect(color, Offset(0f, y), Size(size.width, 1.5.dp.toPx()), alpha = 0.75f)
    }
}

/** Los dos márgenes teñidos, con su borde marcado. */
private fun DrawScope.drawMargins(page: PageMeasure, color: Color) {
    val left = page.left.dp.toPx()
    val right = page.right.dp.toPx()
    val edge = 2.dp.toPx()
    drawRect(color, Offset.Zero, Size(left, size.height), alpha = 0.18f)
    drawRect(color, Offset(left - edge, 0f), Size(edge, size.height))
    drawRect(color, Offset(size.width - right, 0f), Size(right, size.height), alpha = 0.18f)
    drawRect(color, Offset(size.width - right, 0f), Size(edge, size.height))
}
