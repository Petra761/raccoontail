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
import app.raccoontail.domain.formatVolume
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.volumeName

/** Muestra en [snackbar] lo que cambió en un tomo, con "Deshacer". Va fuera de las pantallas. */
@Composable
fun VolumeMessages(viewModel: VolumeActionsViewModel, snackbar: SnackbarHostState) {
    val message by viewModel.message.collectAsStateWithLifecycle()
    val current = message ?: return

    val text =
        when (current) {
            is VolumeMessage.OneVolume ->
                stringResource(
                    R.string.status_changed,
                    volumeName(current.volume.number, withoutNumber = current.series.title),
                    statusName(current.status).lowercase(currentLocale())
                )

            is VolumeMessage.SeveralFinished -> {
                val count = current.change.count
                pluralStringResource(R.plurals.status_finished_volumes, count, count)
            }

            is VolumeMessage.CoverChanged -> stringResource(R.string.cover_changed)

            VolumeMessage.ImageNotOpened -> stringResource(R.string.cover_image_not_opened)

            VolumeMessage.SeriesRemoved -> stringResource(R.string.series_removed)

            VolumeMessage.SeriesNotRemoved -> stringResource(R.string.series_not_removed)

            VolumeMessage.NotABook -> stringResource(R.string.relink_not_a_book)

            is VolumeMessage.OfOtherVolume ->
                stringResource(
                    R.string.relink_of_other_volume,
                    listOfNotNull(
                        current.seriesTitle,
                        current.volumeNumber?.let {
                            stringResource(
                                R.string.review_volume,
                                formatVolume(it, currentLocale())
                            )
                        }
                    ).joinToString(" · ")
                )
        }
    val undo = stringResource(R.string.review_undo).takeIf { current.canUndo }

    LaunchedEffect(current) {
        val result =
            snackbar.showSnackbar(text, actionLabel = undo, duration = SnackbarDuration.Long)
        if (result == SnackbarResult.ActionPerformed) viewModel.undo(current)
        viewModel.onMessageShown(current)
    }
}
