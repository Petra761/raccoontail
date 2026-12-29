package app.raccoontail.player

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.core.withInfiniteAnimationFrameNanos
import androidx.compose.animation.scaleIn
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.currentLocale

/** El lomo es más redondo que los cantos de la derecha. */
private val BookShape = RoundedCornerShape(9.dp, 5.dp, 5.dp, 9.dp)

/** El amarillo del resaltador, el mismo que marca la frase en el lector. */
private val Highlighter = Color(0xFFF6D784)

/** Una pasada del resaltador: avanza, se queda un momento y vuelve a empezar. */
private const val SWEEP_MILLIS = 3_400
private const val SWEPT = 0.72f
private const val STAYS = 0.92f

private const val SHINE_MILLIS = 1_200
private const val NANOS_PER_MILLI = 1_000_000f

/**
 * El libro que se escucha, tumbado y visto por el lomo: la pausa va en su faja y lo que hace, en
 * una etiqueta que recorre el resaltador mientras suena.
 */
@Composable
fun LyingBook(
    state: MiniPlayerState,
    modifier: Modifier = Modifier,
    onOpen: () -> Unit = {},
    onPlayPause: () -> Unit = {},
    onStop: () -> Unit = {}
) = BookTheme(rememberBookPalette(state.label?.spineColor, state.label?.accentColor)) {
    val colors = LocalBookColors.current
    val shine = loopProgress(isRunning = state.loading, millis = SHINE_MILLIS)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .shadow(2.dp, BookShape)
                .clip(BookShape)
                .spine(colors.main, shine = { if (state.loading) shine() else null })
                .heightIn(min = 66.dp)
                .height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        PlayPause(state, onPlayPause, Modifier.padding(start = 14.dp))
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .fillMaxHeight()
                    .clickable(
                        onClickLabel = stringResource(R.string.player_open),
                        role = Role.Button,
                        onClick = onOpen
                    ).padding(horizontal = 12.dp, vertical = 7.dp),
            verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically)
        ) {
            val title = state.label?.title
            if (title != null) {
                Text(
                    text = title,
                    color = colors.onMain,
                    style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 21.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            HighlightedStatus(state)
        }
        IconButton(onClick = onStop) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.player_stop),
                tint = colors.onMain
            )
        }
    }
}

/** La faja del libro, que es el botón de la pausa. */
@Composable
private fun PlayPause(state: MiniPlayerState, onClick: () -> Unit, modifier: Modifier) {
    // Hasta que suene no hay nada que pausar.
    val pauses = state.playing && !state.loading
    Box(
        modifier =
            modifier
                .width(56.dp)
                .fillMaxHeight()
                .clickable(enabled = !state.loading, role = Role.Button, onClick = onClick)
                .band(LocalBookColors.current.main),
        contentAlignment = Alignment.Center
    ) {
        AnimatedContent(
            targetState = pauses,
            transitionSpec = {
                scaleIn(tween(180, easing = Popping), initialScale = 0.6f) togetherWith
                    ExitTransition.None
            },
            label = "pausa"
        ) { isPause ->
            Icon(
                painter = painterResource(if (isPause) R.drawable.ic_pause else R.drawable.ic_play),
                contentDescription =
                    stringResource(if (isPause) R.string.player_pause else R.string.player_resume),
                tint = TintaInk
            )
        }
    }
}

/** Se pasa un poco y vuelve. */
private val Popping = CubicBezierEasing(0.3f, 1.6f, 0.5f, 1f)

/** Lo que hace la voz, en una etiqueta por línea. En pausa, el resaltador se queda donde iba. */
@Composable
private fun HighlightedStatus(state: MiniPlayerState) {
    var layout by remember { mutableStateOf<TextLayoutResult?>(null) }
    val isReading = state.playing && !state.loading
    val sweep = loopProgress(isReading, SWEEP_MILLIS)
    val animates = systemAnimationsEnabled()
    Text(
        text = statusText(state),
        modifier =
            Modifier
                // TalkBack lee el cambio, también si la pausa llega de la notificación.
                .semantics { liveRegion = LiveRegionMode.Polite }
                .padding(horizontal = 7.dp)
                .drawBehind {
                    val lines = layout ?: return@drawBehind
                    val swept =
                        when {
                            state.loading -> 0f
                            !animates -> if (isReading) 1f else 0f
                            else -> highlighted(sweep())
                        }
                    drawLabels(lines, swept)
                },
        color = TintaInk,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis,
        onTextLayout = { layout = it }
    )
}

private fun DrawScope.drawLabels(lines: TextLayoutResult, swept: Float) {
    val margin = 7.dp.toPx()
    val round = CornerRadius(2.dp.toPx())
    repeat(lines.lineCount) { line ->
        val left = lines.getLineLeft(line) - margin
        val top = lines.getLineTop(line)
        val label =
            Size(
                width = lines.getLineRight(line) + margin - left,
                height = lines.getLineBottom(line) - top
            )
        drawRoundRect(Paper, Offset(left, top), label, round)
        drawRoundRect(
            Highlighter,
            Offset(left, top),
            Size(label.width * swept, label.height),
            round
        )
    }
}

/** Cuánto hay resaltado en cada momento de la pasada. */
private fun highlighted(progress: Float) = when {
    progress < SWEPT -> progress / SWEPT
    progress < STAYS -> 1f
    else -> 0f
}

/**
 * Cuánto lleva de una vuelta que se repite, de 0 a 1. Al parar se queda donde iba, y sigue desde
 * ahí. Se lee al dibujar.
 */
@Composable
private fun loopProgress(isRunning: Boolean, millis: Int): () -> Float {
    var elapsed by remember { mutableFloatStateOf(0f) }
    val animates = systemAnimationsEnabled()
    LaunchedEffect(isRunning, animates, millis) {
        if (!isRunning || !animates) return@LaunchedEffect
        var last = withInfiniteAnimationFrameNanos { it }
        while (true) {
            withInfiniteAnimationFrameNanos { now ->
                elapsed = (elapsed + (now - last) / NANOS_PER_MILLI) % millis
                last = now
            }
        }
    }
    return { elapsed / millis }
}

/** "Tomo 2 · leyendo en voz alta" o, si el libro no tiene tomo, "Leyendo en voz alta". */
@Composable
private fun statusText(state: MiniPlayerState): String {
    if (state.loading) return stringResource(R.string.player_loading)
    val number = state.label?.volumeNumber?.let { formatVolume(it, currentLocale()) }
    return when {
        number == null && state.playing -> stringResource(R.string.player_reading)
        number == null -> stringResource(R.string.player_paused)
        state.playing -> stringResource(R.string.player_volume_reading, number)
        else -> stringResource(R.string.player_volume_paused, number)
    }
}

/**
 * El lomo, con luz por arriba y sombra por abajo y en los extremos.
 *
 * @param shine por dónde va el brillo que lo recorre mientras se prepara la voz.
 */
private fun Modifier.spine(color: Color, shine: () -> Float?) = drawWithCache {
    val light = 3.dp.toPx()
    val down =
        Brush.verticalGradient(
            0f to Color.White.copy(alpha = 0.33f),
            light / size.height to Color.White.copy(alpha = 0.33f),
            light / size.height to Color.Transparent,
            0.4f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.27f)
        )
    val across =
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.27f),
            9.dp.toPx() / size.width to Color.Transparent,
            1 - 7.dp.toPx() / size.width to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.2f)
        )
    val shineWidth = size.width * 0.4f
    val gleam =
        Brush.linearGradient(
            0f to Color.Transparent,
            0.5f to Color.White.copy(alpha = 0.33f),
            1f to Color.Transparent,
            start = Offset.Zero,
            end = Offset(shineWidth, shineWidth * 0.18f)
        )
    onDrawWithContent {
        drawRect(color)
        drawRect(down)
        drawRect(across)
        drawContent()
        shine()?.let { progress ->
            val left = -shineWidth + (size.width + shineWidth) * progress
            translate(left) { drawRect(gleam, size = Size(shineWidth, size.height)) }
        }
    }
}

/** La faja de papel, con una línea del color del libro en cada borde. */
private fun Modifier.band(color: Color) = drawWithCache {
    val light = 3.dp.toPx() / size.height
    val shade =
        Brush.verticalGradient(
            0f to Color.White,
            light to Color.White,
            light to Color.Transparent,
            0.45f to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.13f)
        )
    onDrawBehind {
        drawRect(Paper)
        val line = 2.dp.toPx()
        val margin = 3.dp.toPx()
        drawRect(color, Offset(margin, 0f), Size(line, size.height))
        drawRect(color, Offset(size.width - margin - line, 0f), Size(line, size.height))
        drawRect(shade)
    }
}
