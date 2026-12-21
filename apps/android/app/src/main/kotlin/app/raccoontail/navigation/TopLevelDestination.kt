package app.raccoontail.navigation

import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.navigation3.runtime.NavKey
import app.raccoontail.R
import kotlinx.serialization.Serializable

// Rutas: cada pantalla a la que se puede navegar tiene una. Llevan
// @Serializable para que Android pueda guardar la navegación si cierra la app
// en segundo plano y restaurarla al volver.

@Serializable
data object HomeRoute : NavKey

@Serializable
data object BooksRoute : NavKey

@Serializable
data object MoreRoute : NavKey

/** Destinos de la barra inferior, en el orden en que aparecen. */
enum class TopLevelDestination(
    val route: NavKey,
    @param:StringRes val label: Int,
    @param:DrawableRes val selectedIcon: Int,
    @param:DrawableRes val unselectedIcon: Int
) {
    HOME(
        route = HomeRoute,
        label = R.string.nav_home,
        selectedIcon = R.drawable.ic_home_filled,
        unselectedIcon = R.drawable.ic_home_outlined
    ),
    BOOKS(
        route = BooksRoute,
        label = R.string.nav_books,
        selectedIcon = R.drawable.ic_book_filled,
        unselectedIcon = R.drawable.ic_book_outlined
    ),
    MORE(
        route = MoreRoute,
        label = R.string.nav_more,
        selectedIcon = R.drawable.ic_more_horiz,
        unselectedIcon = R.drawable.ic_more_horiz
    )
}
