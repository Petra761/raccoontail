package app.raccoontail.volume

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
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.volumeName

/** Muestra en [snackbar] los cambios de estado, con "Deshacer". Va fuera de las pantallas. */
@Composable
fun VolumeMessages(viewModel: VolumeActionsViewModel, snackbar: SnackbarHostState) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    val current = message ?: return

    val text =
        when (current) {
            is StatusMessage.OneVolume ->
                stringResource(
                    R.string.status_changed,
                    volumeName(current.volume.number, withoutNumber = current.series.title),
                    statusName(current.status).lowercase(currentLocale())
                )

            is StatusMessage.SeveralFinished -> {
                val count = current.change.count
                pluralStringResource(R.plurals.status_finished_volumes, count, count)
            }
        }
    val undo = stringResource(R.string.review_undo)

    LaunchedEffect(current) {
        val result =
            snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) viewModel.undo(current)
        viewModel.onMessageShown(current)
    }
}
