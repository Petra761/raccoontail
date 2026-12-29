package app.raccoontail.ending

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.math.floor
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** El final de [volume], un tomo de [series]. */
data class EndOfVolumeState(val series: ShelfSeries, val volume: ShelfVolume) {
    /** En `false`, solo se ojeó. */
    val isFinished: Boolean get() = volume.status == ReadingStatus.FINISHED

    /** El tomo que sigue, si está en la biblioteca. Con el 2 y el 4 no hay: falta el 3. */
    val next: ShelfVolume?
        get() {
            val number = volume.number ?: return null
            return series.volumeAfter(volume)?.takeIf { (it.number ?: 0.0) <= wholeAfter(number) }
        }

    /** El que está antes en la repisa. */
    val previous: ShelfVolume?
        get() {
            val number = volume.number ?: return null
            return series.volumes.lastOrNull { it.number != null && it.number!! < number }
        }

    /** El tomo que aún no se tiene. Siempre es entero: tras el 1,5 falta el 2. */
    val missingNumber: Double?
        get() = volume.number?.takeIf { next == null }?.let(::wholeAfter)
}

private fun wholeAfter(number: Double) = floor(number) + 1

@HiltViewModel(assistedFactory = EndOfVolumeViewModel.Factory::class)
class EndOfVolumeViewModel @AssistedInject constructor(
    @Assisted private val volumeId: Long,
    series: SeriesRepository,
    private val statuses: ReadingStatusRepository
) : ViewModel() {
    /** Es `null` mientras se lee de la base de datos. */
    val uiState: StateFlow<EndOfVolumeState?> =
        series.shelf
            .map { shelf -> shelf.firstNotNullOfOrNull(::endIn) }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** El usuario dice que sí lo leyó. */
    fun markFinished() {
        viewModelScope.launch { statuses.setStatus(volumeId, ReadingStatus.FINISHED) }
    }

    private fun endIn(series: ShelfSeries): EndOfVolumeState? =
        series.volumes.find { it.id == volumeId }?.let { EndOfVolumeState(series, it) }

    @AssistedFactory
    interface Factory {
        fun create(volumeId: Long): EndOfVolumeViewModel
    }
}
