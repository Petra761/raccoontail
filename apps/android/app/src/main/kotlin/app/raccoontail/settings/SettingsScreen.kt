package app.raccoontail.settings

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.PlaceholderScreen

/** Ajustes (V17): tendrá las carpetas, los archivos ignorados y las opciones. */
@Composable
fun SettingsScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.settings_title),
        message = stringResource(R.string.settings_empty),
        onBack = onBack,
        modifier = modifier
    )
}
