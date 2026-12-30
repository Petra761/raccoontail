package app.raccoontail.ui.components

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.Stable
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.launch

/**
 * Lo que se acaba de quitar de una lista. Los datos cambian al momento, pero cada cosa se queda
 * en su sitio, sin poder tocarse, hasta que termina de irse.
 *
 * @param millis lo que tarda en irse.
 */
@Stable
class Departures<T : Any>(
    private val millis: Int,
    private val scope: CoroutineScope,
    private val idOf: (T) -> Long
) {
    private class Departure<T>(val item: T, val previousId: Long?) {
        val progress = Animatable(0f)
    }

    private val leaving = mutableStateListOf<Departure<T>>()

    /** [items] y, en su sitio, los que todavía se están yendo. */
    fun withLeaving(items: List<T>): List<T> {
        if (leaving.isEmpty()) return items
        val shown = items.toMutableList()
        for (departure in leaving) {
            if (shown.any { idOf(it) == idOf(departure.item) }) continue
            // Si el de delante también se fue, su sitio es el primero.
            val previous = shown.indexOfFirst { idOf(it) == departure.previousId }
            shown.add(previous + 1, departure.item)
        }
        return shown
    }

    /** Se quita [item] de [shown], la lista tal como se ve. */
    fun start(item: T, shown: List<T>) {
        if (isLeaving(item)) return
        val previous = shown.getOrNull(shown.indexOf(item) - 1)
        val departure = Departure(item, previous?.let(idOf))
        leaving += departure
        scope.launch {
            departure.progress.animateTo(1f, tween(millis, easing = LinearEasing))
            leaving -= departure
        }
    }

    fun isLeaving(item: T): Boolean = leaving.any { idOf(it.item) == idOf(item) }

    /** Cuánto se ha ido, de 0 a 1. Se lee al dibujar. */
    fun progressOf(item: T): Float =
        leaving.find { idOf(it.item) == idOf(item) }?.progress?.value ?: 0f
}

@Composable
fun <T : Any> rememberDepartures(millis: Int, idOf: (T) -> Long): Departures<T> {
    val scope = rememberCoroutineScope()
    return remember { Departures(millis, scope, idOf) }
}
