package app.raccoontail.search

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.PlaceholderScreen

/** Búsqueda (V06): tendrá el campo de texto y los resultados de la biblioteca. */
@Composable
fun SearchScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.search_title),
        message = stringResource(R.string.search_empty),
        onBack = onBack,
        modifier = modifier
    )
}
