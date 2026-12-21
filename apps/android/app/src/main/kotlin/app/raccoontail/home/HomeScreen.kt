package app.raccoontail.home

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.EmptyScreen

/** Inicio: tendrá "Continúa leyendo" y lo último importado. */
@Composable
fun HomeScreen(modifier: Modifier = Modifier) {
    EmptyScreen(message = stringResource(R.string.home_empty), modifier = modifier)
}
