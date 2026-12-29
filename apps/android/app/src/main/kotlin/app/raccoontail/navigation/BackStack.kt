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
    // El fin del tomo es del lector que se cierra.
    removeAll { it is ReaderRoute || it is EndOfVolumeRoute }
    add(route)
}

/** Vuelve a [route] si ya estaba abierta; si no, la abre encima. */
fun MutableList<NavKey>.openOrReturnTo(route: NavKey) {
    if (route !in this) {
        add(route)
    } else {
        while (last() != route) removeAt(lastIndex)
    }
}

/** Cierra las pantallas con las que se corrige un libro o una serie: ya se guardó. */
fun MutableList<NavKey>.closeCorrection() {
    removeAll { it.isCorrection }
}

internal val NavKey.isCorrection: Boolean
    get() = this is IdentifyRoute || this is IdentifyDetailsRoute || this is EditBooksRoute

/** La serie se unió a otra: su ficha pasa a ser la de la que queda. */
fun MutableList<NavKey>.replaceSeries(oldId: Long, newId: Long) {
    replaceAll { if (it == SeriesRoute(oldId)) SeriesRoute(newId) else it }
}
