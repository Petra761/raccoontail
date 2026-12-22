package app.raccoontail.series

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.PlaceholderScreen

/** Ficha de serie (V07): tendrá todos los tomos con su estado y progreso. */
@Composable
fun SeriesScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.series_title),
        message = stringResource(R.string.series_empty),
        onBack = onBack,
        modifier = modifier
    )
}
