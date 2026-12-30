package app.raccoontail.search

import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import app.raccoontail.domain.SearchMatch

private val Highlighter = Color(0xFFF6D784)
private val DarkHighlighter = Color(0xFF75571C)

private const val SWEEP_MILLIS = 260

/** Qué parte del alto del renglón pinta el resaltador, desde arriba y hasta abajo. */
private const val MARK_TOP = 0.12f
private const val MARK_BOTTOM = 0.94f

/** El texto de [match] con lo buscado pasado por el resaltador, dentro de [sentence] si se da. */
@Composable
internal fun MarkedText(match: SearchMatch, style: TextStyle, @StringRes sentence: Int? = null) {
    val text = if (sentence == null) match.text else stringResource(sentence, match.text)
    val offset = text.lastIndexOf(match.text)
    val color = if (isSystemInDarkTheme()) DarkHighlighter else Highlighter
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    // Al aparecer el resultado, el resaltador pasa de izquierda a derecha.
    // Solo la primera vez, y no al volver de otra pantalla.
    var isMarked by rememberSaveable { mutableStateOf(false) }
    val sweep = remember { Animatable(if (isMarked) 1f else 0f) }
    LaunchedEffect(Unit) {
        isMarked = true
        sweep.animateTo(1f, tween(SWEEP_MILLIS, delayMillis = 80, easing = FastOutSlowInEasing))
    }
    Text(
        text = text,
        modifier =
            Modifier.drawBehind {
                val lines = layout ?: return@drawBehind
                val slant = 2.dp.toPx()
                for (range in match.ranges) {
                    val marked = lines.boxes(offset + range.first, offset + range.last + 1)
                    for (box in marked) {
                        drawPath(stroke(box, sweep.value, slant), color)
                    }
                }
            },
        onTextLayout = { layout = it },
        style = style
    )
}

/** Los rectángulos que ocupan las letras de [start] a [end]: uno por renglón. */
private fun TextLayoutResult.boxes(start: Int, end: Int): List<Rect> {
    val last = end.coerceAtMost(layoutInput.text.length)
    // Mientras se escribe, el texto puede ir un instante por delante de su medida.
    if (start >= last) return emptyList()
    return (getLineForOffset(start)..getLineForOffset(last - 1)).map { line ->
        val from = maxOf(start, getLineStart(line))
        val to = minOf(last, getLineEnd(line, visibleEnd = true))
        val height = getLineBottom(line) - getLineTop(line)
        Rect(
            left = getHorizontalPosition(from, usePrimaryDirection = true),
            top = getLineTop(line) + height * MARK_TOP,
            right = if (to > from) getBoundingBox(to - 1).right else 0f,
            bottom = getLineTop(line) + height * MARK_BOTTOM
        )
    }
}

/** Una pasada de resaltador: un poco más ancha que las letras y con los extremos inclinados. */
private fun stroke(box: Rect, progress: Float, slant: Float) = Path().apply {
    val right = box.left + (box.width + slant) * progress
    moveTo(box.left, box.top)
    lineTo(right, box.top)
    lineTo(right - slant, box.bottom)
    lineTo(box.left - slant, box.bottom)
    close()
}
