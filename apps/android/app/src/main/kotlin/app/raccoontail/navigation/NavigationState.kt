package app.raccoontail.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSerializable
import androidx.compose.runtime.setValue
import androidx.lifecycle.viewmodel.navigation3.rememberViewModelStoreNavEntryDecorator
import androidx.navigation3.runtime.NavBackStack
import androidx.navigation3.runtime.NavEntry
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.rememberDecoratedNavEntries
import androidx.navigation3.runtime.rememberNavBackStack
import androidx.navigation3.runtime.rememberSaveableStateHolderNavEntryDecorator
import androidx.navigation3.runtime.serialization.NavKeySerializer

// Basado en la receta "Multiple back stacks" de Navigation 3:
// https://github.com/android/nav3-recipes

/**
 * Crea el estado de la navegación y lo conserva al girar el celular y cuando
 * Android cierra la app en segundo plano.
 */
@Composable
fun rememberNavigationState(startRoute: NavKey, topLevelRoutes: Set<NavKey>): NavigationState {
    val topLevelRoute =
        rememberSerializable(stateSerializer = NavKeySerializer()) {
            mutableStateOf(startRoute)
        }
    // Un historial por pestaña: al cambiar de pestaña y volver, cada una sigue
    // donde estaba.
    val backStacks = topLevelRoutes.associateWith { route -> rememberNavBackStack(route) }

    return remember(startRoute, topLevelRoutes) {
        NavigationState(startRoute, topLevelRoute, backStacks)
    }
}

/**
 * Estado de la navegación: qué pestaña está activa y el historial de cada
 * una. No se cambia por sí mismo; lo cambia [Navigator].
 *
 * @property startRoute pestaña inicial. "Atrás" siempre vuelve a ella antes
 *   de salir de la app.
 * @property backStacks historial de pantallas de cada pestaña.
 */
class NavigationState(
    val startRoute: NavKey,
    topLevelRoute: MutableState<NavKey>,
    val backStacks: Map<NavKey, NavBackStack<NavKey>>
) {
    /** Pestaña activa de la barra inferior. */
    var topLevelRoute: NavKey by topLevelRoute

    /**
     * Convierte el historial en las entradas que dibuja `NavDisplay`. Cada
     * entrada guarda su propio estado (desplazamiento de listas, ViewModel...).
     */
    @Composable
    fun toDecoratedEntries(entryProvider: (NavKey) -> NavEntry<NavKey>): List<NavEntry<NavKey>> {
        val decoratedEntries =
            backStacks.mapValues { (_, stack) ->
                rememberDecoratedNavEntries(
                    backStack = stack,
                    entryDecorators =
                        listOf(
                            rememberSaveableStateHolderNavEntryDecorator(),
                            rememberViewModelStoreNavEntryDecorator()
                        ),
                    entryProvider = entryProvider
                )
            }
        // Solo se muestran la pestaña inicial y, si es otra, la activa encima.
        val routesInUse =
            if (topLevelRoute == startRoute) {
                listOf(startRoute)
            } else {
                listOf(startRoute, topLevelRoute)
            }
        return routesInUse.flatMap { decoratedEntries[it].orEmpty() }
    }
}
