package app.raccoontail.review

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.ui.components.PlaceholderScreen

/** Revisión (V11): tendrá los libros nuevos por aprobar, agrupados por serie. */
@Composable
fun ReviewScreen(onBack: () -> Unit, modifier: Modifier = Modifier) {
    PlaceholderScreen(
        title = stringResource(R.string.review_title),
        message = stringResource(R.string.review_empty),
        onBack = onBack,
        modifier = modifier
    )
}
