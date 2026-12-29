package app.raccoontail.design

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import kotlin.time.Duration.Companion.milliseconds
import kotlinx.coroutines.delay

private val APPEARS_AFTER = 1_000.milliseconds
private val STAYS_AT_LEAST = 500.milliseconds

/**
 * Dice si hay que enseñar que se está esperando. Así no parpadea: es `true` cuando [isWaiting]
 * dura más de 1 segundo y, desde entonces, al menos medio.
 */
@Composable
fun rememberLateWait(isWaiting: Boolean): Boolean {
    var isShown by remember { mutableStateOf(false) }
    var canHide by remember { mutableStateOf(false) }
    LaunchedEffect(isShown) {
        canHide = false
        if (isShown) {
            delay(STAYS_AT_LEAST)
            canHide = true
        }
    }
    LaunchedEffect(isWaiting, canHide) {
        if (!isWaiting) {
            if (canHide) isShown = false
        } else if (!isShown) {
            delay(APPEARS_AFTER)
            isShown = true
        }
    }
    return isShown
}
