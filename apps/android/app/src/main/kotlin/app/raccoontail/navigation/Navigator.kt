package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey

/** Atiende las órdenes de navegar y de volver atrás cambiando [state]. */
class Navigator(private val state: NavigationState) {
    /** Va a [route]: si es una pestaña, cambia a ella; si no, la abre encima. */
    fun navigate(route: NavKey) {
        if (route in state.backStacks.keys) {
            state.topLevelRoute = route
        } else {
            state.backStacks.getValue(state.topLevelRoute).add(route)
        }
    }

    /**
     * Vuelve atrás: cierra la pantalla de encima o, si ya está en la base de
     * una pestaña, vuelve a la pestaña inicial.
     */
    fun goBack() {
        val currentStack = state.backStacks.getValue(state.topLevelRoute)
        if (currentStack.last() == state.topLevelRoute) {
            state.topLevelRoute = state.startRoute
        } else {
            currentStack.removeLastOrNull()
        }
    }
}
