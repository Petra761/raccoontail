package app.raccoontail.ui.components

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.remember

/**
 * Si [list] está al principio, la deja ahí cuando algo nuevo pasa a ser lo primero. Sin esto,
 * Compose no se separa de lo que ya se veía y lo nuevo queda escondido delante.
 *
 * @param firstKey identifica lo primero de la lista.
 */
@Composable
fun KeepAtStart(list: LazyListState, firstKey: Any?) {
    val shown = remember { ShownFirst(firstKey) }
    SideEffect {
        if (shown.key == firstKey) return@SideEffect
        shown.key = firstKey
        val isAtStart = list.firstVisibleItemIndex == 0 && list.firstVisibleItemScrollOffset == 0
        if (isAtStart) list.requestScrollToItem(0)
    }
}

/** Lo que la lista tenía primero. No es un estado: cambiarlo no debe redibujar nada. */
private class ShownFirst(var key: Any?)
