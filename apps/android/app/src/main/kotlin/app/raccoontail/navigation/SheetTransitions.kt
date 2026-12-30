package app.raccoontail.navigation

import androidx.compose.animation.ContentTransform
import androidx.compose.animation.ExperimentalAnimationApi
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.unveilIn
import androidx.compose.animation.veilOut
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.raccoontail.design.LocalBookColors

private const val ENTER_MILLIS = 280
private const val LEAVE_MILLIS = 240

/** La de debajo se corre un poco hacia la izquierda: una parte de su ancho entre esta. */
private const val BEHIND = 7

/** Llega rápido y frena al final, como una hoja que se desliza sobre la mesa. */
private val Settling = CubicBezierEasing(0.33f, 1f, 0.68f, 1f)
private val Shade = Color.Black.copy(alpha = 0.28f)

private val MainEdge = 5.dp
private val AccentEdge = 3.dp

/** La pantalla nueva entra como una hoja desde la derecha y tapa la de antes. */
@OptIn(ExperimentalAnimationApi::class)
fun sheetEnters(): ContentTransform =
    slideInHorizontally(tween(ENTER_MILLIS, easing = Settling)) { it } togetherWith
        slideOutHorizontally(tween(ENTER_MILLIS, easing = Settling)) { -it / BEHIND } +
        veilOut(tween(ENTER_MILLIS), Shade)

/** Lo contrario de [sheetEnters]. Con el gesto de volver, la hoja sigue al dedo. */
@OptIn(ExperimentalAnimationApi::class)
fun sheetLeaves(): ContentTransform =
    slideInHorizontally(tween(LEAVE_MILLIS, easing = Settling)) { -it / BEHIND } +
        unveilIn(tween(LEAVE_MILLIS), Shade) togetherWith
        slideOutHorizontally(tween(LEAVE_MILLIS, easing = Settling)) { it }

/** El canto de la hoja, justo fuera de la pantalla: solo se ve mientras entra o sale. */
@Composable
fun Modifier.sheetEdge(): Modifier {
    val colors = LocalBookColors.current
    return drawBehind {
        val main = MainEdge.toPx()
        val accent = AccentEdge.toPx()
        drawRect(colors.main, Offset(-main - accent, 0f), size.copy(width = main))
        drawRect(colors.accent, Offset(-accent, 0f), size.copy(width = accent))
    }
}
