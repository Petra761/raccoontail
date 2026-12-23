package app.raccoontail.review

import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R

/**
 * Muestra en [snackbar] qué pasó en la revisión, con "Deshacer" si se puede. Va fuera de las
 * pantallas para que el aviso siga al cambiar de una a otra.
 */
@Composable
fun ReviewMessages(viewModel: ReviewViewModel, snackbar: SnackbarHostState) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    val current = message ?: return

    val text =
        when (current) {
            is ReviewMessage.Approved -> {
                val count = current.approval.fileIds.size
                pluralStringResource(R.plurals.review_approved, count, count)
            }

            is ReviewMessage.Ignored -> stringResource(R.string.review_ignored)

            is ReviewMessage.SeriesIdentified -> stringResource(R.string.review_identified)

            is ReviewMessage.SuggestionDismissed -> stringResource(R.string.review_dismissed)

            ReviewMessage.Replaced -> stringResource(R.string.review_replaced)

            ReviewMessage.NotReplaced -> stringResource(R.string.review_not_replaced)
        }
    val canUndo = current != ReviewMessage.Replaced && current != ReviewMessage.NotReplaced
    val undo = stringResource(R.string.review_undo)

    LaunchedEffect(current) {
        val result =
            snackbar.showSnackbar(
                message = text,
                actionLabel = if (canUndo) undo else null,
                duration = SnackbarDuration.Long
            )
        if (result == SnackbarResult.ActionPerformed) viewModel.undo(current)
        viewModel.onMessageShown(current)
    }
}
