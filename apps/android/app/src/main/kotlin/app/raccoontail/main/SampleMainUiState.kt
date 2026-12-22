package app.raccoontail.main

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import app.raccoontail.R

/**
 * Datos inventados para ver la estructura y poder abrir todas las pantallas.
 * Este archivo se borra cuando la biblioteca guarde libros de verdad.
 */
@Composable
fun sampleMainUiState(): MainUiState {
    val seriesA = stringResource(R.string.sample_series_a)
    val seriesB = stringResource(R.string.sample_series_b)
    val seriesC = stringResource(R.string.sample_series_c)
    return MainUiState(
        pendingReviewCount = 3,
        continueReading =
            listOf(
                ReadingSeries(seriesId = 1, title = seriesA, volumeNumber = 2, progress = 0.6f),
                ReadingSeries(seriesId = 2, title = seriesB, volumeNumber = 5, progress = 0.15f)
            ),
        shelf =
            listOf(
                ShelfSeries(seriesId = 1, title = seriesA),
                ShelfSeries(seriesId = 2, title = seriesB),
                ShelfSeries(seriesId = 3, title = seriesC)
            )
    )
}
