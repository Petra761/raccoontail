package app.raccoontail.ui.components

import android.animation.ValueAnimator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue

/**
 * Dice si el celular permite animaciones. Es `false` cuando la persona activó
 * "Quitar animaciones" en los ajustes de accesibilidad, y se entera al momento
 * si lo cambia con la app abierta.
 */
@Composable
fun systemAnimationsEnabled(): Boolean {
    var enabled by remember { mutableStateOf(ValueAnimator.areAnimatorsEnabled()) }
    DisposableEffect(Unit) {
        // La escala es la velocidad de las animaciones del sistema: 0 las apaga.
        val listener = ValueAnimator.DurationScaleChangeListener { scale -> enabled = scale != 0f }
        ValueAnimator.registerDurationScaleChangeListener(listener)
        onDispose { ValueAnimator.unregisterDurationScaleChangeListener(listener) }
    }
    return enabled
}
