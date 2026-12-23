package app.raccoontail.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.ShelfSeries
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn

@HiltViewModel(assistedFactory = SeriesViewModel.Factory::class)
class SeriesViewModel @AssistedInject constructor(
    @Assisted seriesId: Long,
    repository: SeriesRepository
) : ViewModel() {
    /** Es `null` mientras se lee de la base de datos. */
    val series: StateFlow<ShelfSeries?> =
        repository.shelf
            .map { shelf -> shelf.find { it.id == seriesId } }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    @AssistedFactory
    interface Factory {
        fun create(seriesId: Long): SeriesViewModel
    }
}
