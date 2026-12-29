package app.raccoontail.design

import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.inset
import androidx.compose.ui.unit.dp

/** Dónde se queda la faja con las animaciones quitadas, de 0 (arriba) a 1. */
private const val STILL = 0.5f

/**
 * Un libro que aún no llega: una faja sube y baja por su sitio. El tamaño lo pone [modifier].
 * TalkBack no la lee: quien la usa dice qué se espera.
 *
 * @param isOverPicture debajo ya hay algo que se tiene que ver.
 */
@Composable
fun SlidingObi(modifier: Modifier = Modifier, isOverPicture: Boolean = false) {
    val colors = LocalBookColors.current
    val place =
        if (systemAnimationsEnabled()) {
            rememberInfiniteTransition(label = "faja").animateFloat(
                initialValue = 0.06f,
                targetValue = 0.94f,
                animationSpec =
                    infiniteRepeatable(
                        tween(durationMillis = 1300, easing = FastOutSlowInEasing),
                        RepeatMode.Reverse
                    ),
                label = "sitio"
            )
        } else {
            null
        }
    Spacer(
        modifier.clipToBounds().drawBehind {
            if (!isOverPicture) drawRect(colors.paperStrong)
            drawBand(colors, place?.value ?: STILL)
        }
    )
}

private fun DrawScope.drawBand(colors: BookColors, place: Float) {
    val height = 24.dp.toPx()
    val top = (size.height - height) * place
    inset(left = 0f, top = top, right = 0f, bottom = size.height - top - height) {
        drawObi(colors.main, colors.accent)
    }
}

@PiecePreviews
@Composable
private fun SlidingObiPreview() = PiecePreview {
    SlidingObi(Modifier.width(88.dp).height(132.dp))
}
