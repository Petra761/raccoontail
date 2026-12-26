package app.raccoontail.series

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.data.series.ShelfSettingsRepository
import app.raccoontail.domain.ShelfSeries
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** @property showSpines en la cabecera, los demás tomos se ven de lomo. */
data class SeriesUiState(val series: ShelfSeries, val showSpines: Boolean)

@HiltViewModel(assistedFactory = SeriesViewModel.Factory::class)
class SeriesViewModel @AssistedInject constructor(
    @Assisted private val seriesId: Long,
    private val repository: SeriesRepository,
    settings: ShelfSettingsRepository
) : ViewModel() {
    /** Es `null` mientras se lee de la base de datos. */
    val uiState: StateFlow<SeriesUiState?> =
        combine(repository.shelf, settings.settings) { shelf, settings ->
            shelf.find { it.id == seriesId }?.let { SeriesUiState(it, settings.showSpines) }
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun setFavorite(favorite: Boolean) {
        viewModelScope.launch { repository.setFavorite(seriesId, favorite) }
    }

    @AssistedFactory
    interface Factory {
        fun create(seriesId: Long): SeriesViewModel
    }
}
