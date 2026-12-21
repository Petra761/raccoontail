package app.raccoontail.more

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.EmptyScreen

/** Más: tendrá las carpetas vigiladas, la lista de revisión y los ajustes. */
@Composable
fun MoreScreen(modifier: Modifier = Modifier) {
    EmptyScreen(message = stringResource(R.string.more_empty), modifier = modifier)
}
