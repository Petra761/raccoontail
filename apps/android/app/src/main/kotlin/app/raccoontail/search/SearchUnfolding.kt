package app.raccoontail.search

import androidx.compose.animation.EnterExitState
import androidx.compose.animation.EnterTransition
import androidx.compose.animation.ExitTransition
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.tween
import androidx.compose.animation.togetherWith
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.State
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.navigation3.ui.LocalNavAnimatedContentScope
import androidx.navigation3.ui.NavDisplay

private const val UNFOLD_MILLIS = 300
private const val FOLD_MILLIS = 220

/** La búsqueda se abre y se cierra encima de la pantalla principal, que no se mueve. */
val SearchTransitions: Map<String, Any> =
    NavDisplay.transitionSpec {
        EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
    } +
        NavDisplay.popTransitionSpec {
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        } +
        NavDisplay.predictivePopTransitionSpec { _ ->
            EnterTransition.None togetherWith ExitTransition.KeepUntilTransitionsFinished
        }

/**
 * Cuánto se ha desplegado la búsqueda, de 0 a 1. Con el gesto de volver sigue al dedo.
 *
 * @param isCovered hay otra pantalla encima, como la ficha de un resultado: entonces se queda
 *   desplegada, porque la que se mueve es la otra.
 */
@Composable
fun searchUnfolding(isCovered: Boolean): State<Float> {
    val transition = LocalNavAnimatedContentScope.current.transition
    // Al volver de un resultado ya estaba desplegada.
    var hasEntered by rememberSaveable { mutableStateOf(false) }
    val isIn = transition.currentState == EnterExitState.Visible
    LaunchedEffect(isIn) { if (isIn) hasEntered = true }
    return transition.animateFloat(
        transitionSpec = {
            val millis = if (targetState == EnterExitState.Visible) UNFOLD_MILLIS else FOLD_MILLIS
            tween(millis, easing = LinearEasing)
        },
        label = "búsqueda"
    ) { state ->
        when (state) {
            EnterExitState.PreEnter -> if (hasEntered) 1f else 0f
            EnterExitState.Visible -> 1f
            EnterExitState.PostExit -> if (isCovered) 1f else 0f
        }
    }
}
