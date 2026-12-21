package app.raccoontail

import android.content.res.Configuration
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Icon
import androidx.compose.material3.NavigationBar
import androidx.compose.material3.NavigationBarItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.navigation3.runtime.NavKey
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.books.BooksScreen
import app.raccoontail.home.HomeScreen
import app.raccoontail.more.MoreScreen
import app.raccoontail.navigation.BooksRoute
import app.raccoontail.navigation.HomeRoute
import app.raccoontail.navigation.MoreRoute
import app.raccoontail.navigation.Navigator
import app.raccoontail.navigation.TopLevelDestination
import app.raccoontail.navigation.rememberNavigationState
import app.raccoontail.ui.theme.RaccoonTailTheme

/** Estructura principal: la pantalla activa arriba y la barra inferior abajo. */
@Composable
fun RaccoonTailApp() {
    val navigationState =
        rememberNavigationState(
            startRoute = HomeRoute,
            topLevelRoutes = TopLevelDestination.entries.map { it.route }.toSet()
        )
    val navigator = remember(navigationState) { Navigator(navigationState) }

    // Qué pantalla corresponde a cada ruta.
    val entryProvider =
        entryProvider {
            entry<HomeRoute> { HomeScreen() }
            entry<BooksRoute> { BooksScreen() }
            entry<MoreRoute> { MoreScreen() }
        }

    // Scaffold reparte el espacio y deja libre la zona de las barras del
    // sistema (la app se dibuja de borde a borde, ver MainActivity).
    Scaffold(
        bottomBar = {
            BottomBar(
                currentRoute = navigationState.topLevelRoute,
                onSelect = { destination -> navigator.navigate(destination.route) }
            )
        }
    ) { innerPadding ->
        NavDisplay(
            entries = navigationState.toDecoratedEntries(entryProvider),
            onBack = navigator::goBack,
            modifier = Modifier.padding(innerPadding).consumeWindowInsets(innerPadding)
        )
    }
}

/** Barra inferior con Inicio, Libros y Más. */
@Composable
private fun BottomBar(currentRoute: NavKey, onSelect: (TopLevelDestination) -> Unit) {
    NavigationBar {
        TopLevelDestination.entries.forEach { destination ->
            val selected = destination.route == currentRoute
            val iconRes = if (selected) destination.selectedIcon else destination.unselectedIcon
            NavigationBarItem(
                selected = selected,
                onClick = { onSelect(destination) },
                icon = {
                    Icon(
                        painter = painterResource(iconRes),
                        // El texto de la etiqueta ya describe el botón.
                        contentDescription = null
                    )
                },
                label = { Text(stringResource(destination.label)) }
            )
        }
    }
}

@Preview(name = "Claro")
@Preview(name = "Oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun RaccoonTailAppPreview() {
    RaccoonTailTheme {
        RaccoonTailApp()
    }
}
