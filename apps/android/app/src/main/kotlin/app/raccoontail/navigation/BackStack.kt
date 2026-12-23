package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey

// El historial es la lista de pantallas abiertas: la última es la que se ve.
// Navegar es agregar una al final y volver atrás es quitarla.

/** Abre [route] encima. Si ya es la que se ve (doble toque), no hace nada. */
fun MutableList<NavKey>.open(route: NavKey) {
    if (lastOrNull() != route) add(route)
}

/**
 * Cierra la pantalla de encima. La principal nunca se quita: Navigation 3 falla
 * si el historial queda vacío. Salir de la app desde ella lo resuelve Android.
 */
fun MutableList<NavKey>.goBack() {
    if (size > 1) removeAt(lastIndex)
}

/** Cierra [route] solo si sigue abierta. Sirve para las pantallas que se cierran solas. */
fun MutableList<NavKey>.close(route: NavKey) {
    if (size > 1) remove(route)
}

/**
 * Abre un libro pedido desde fuera de la app. Si se estaba leyendo otro, lo cierra: solo hay
 * un lector abierto a la vez.
 */
fun MutableList<NavKey>.openInsteadOfCurrentBook(route: ReaderRoute) {
    if (lastOrNull() == route) return
    removeAll { it is ReaderRoute }
    add(route)
}
