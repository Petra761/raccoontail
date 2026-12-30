package app.raccoontail.player

import android.content.res.Configuration
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.data.series.BookLabel
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.flight.coverPlace

private const val SLIDE_MILLIS = 220

/** Si el mini reproductor se ve, y si todavía está subiendo o bajando. */
@Composable
fun rememberMiniPlayerVisibility(isVisible: Boolean): MutableTransitionState<Boolean> {
    val visibility = remember { MutableTransitionState(isVisible) }
    visibility.targetState = isVisible
    return visibility
}

/** Ya está en su sitio. */
val MutableTransitionState<Boolean>.isSettled: Boolean get() = currentState && targetState

/**
 * Mini reproductor (V28): el libro que se escucha, tumbado en su tabla. Pausa o detiene la voz
 * sin volver a él; tocar el nombre lo abre.
 *
 * @param state es `null` si no hay voz: entonces baja y desaparece.
 * @param slides con `false` aparece y se va de golpe.
 */
@Composable
fun MiniPlayerBar(
    state: MiniPlayerState?,
    visibility: MutableTransitionState<Boolean>,
    slides: Boolean,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit
) {
    // Mientras baja sigue enseñando el libro que era.
    val last = remember { LastState() }
    if (state != null) last.value = state
    AnimatedVisibility(
        visibleState = visibility,
        enter =
            if (slides) slideInVertically(tween(SLIDE_MILLIS)) { it } else EnterTransition.None,
        exit = if (slides) slideOutVertically(tween(SLIDE_MILLIS)) { it } else ExitTransition.None
    ) {
        last.value?.let { MiniPlayer(it, onOpen, onPlayPause, onStop) }
    }
}

private class LastState {
    var value: MiniPlayerState? = null
}

/** Va pegado al borde de abajo, así que deja libre él mismo la barra de Android. */
@Composable
private fun MiniPlayer(
    state: MiniPlayerState,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit
) = BookTheme(rememberBookPalette(state.label?.spineColor, state.label?.accentColor)) {
    val colors = LocalBookColors.current
    val edges =
        WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom)
    Column(
        Modifier
            .fillMaxWidth()
            // Lo de debajo no se toca a través de la barra.
            .pointerInput(Unit) {}
            .background(colors.background)
            .drawBehind { drawRect(colors.line, size = Size(size.width, 1.dp.toPx())) }
            .windowInsetsPadding(edges)
            .padding(top = 10.dp)
    ) {
        val volumeId = state.label?.volumeId
        LyingBook(
            state = state,
            modifier =
                Modifier
                    .padding(horizontal = 10.dp)
                    .then(if (volumeId == null) Modifier else Modifier.coverPlace(volumeId)),
            onOpen = onOpen,
            onPlayPause = onPlayPause,
            onStop = onStop
        )
        // La tabla, del color de la obra.
        Spacer(
            Modifier.fillMaxWidth().height(9.dp).drawBehind {
                val top = 6.dp.toPx()
                drawRect(colors.paperStrong, size = Size(size.width, top))
                drawRect(colors.line, Offset(0f, top), Size(size.width, size.height - top))
            }
        )
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MiniPlayerPreview() {
    RaccoonTailTheme {
        MiniPlayer(
            state =
                MiniPlayerState(
                    bookUri = "",
                    label = BookLabel("La estación de Minami", 2.0, spineColor = 0xB8436A),
                    loading = false,
                    playing = true
                ),
            onOpen = {},
            onPlayPause = {},
            onStop = {}
        )
    }
}
