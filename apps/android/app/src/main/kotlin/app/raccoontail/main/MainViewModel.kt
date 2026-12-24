package app.raccoontail.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.data.series.ShelfSettingsRepository
import app.raccoontail.data.series.ShelfView
import app.raccoontail.data.series.SpineColorRepository
import app.raccoontail.data.voice.VoiceSettingsRepository
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfOrder
import app.raccoontail.folders.AddFolderResult
import app.raccoontail.folders.FolderChooser
import app.raccoontail.folders.FolderScanner
import app.raccoontail.shelf.ShelfUiState
import app.raccoontail.shelf.shelfUiState
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Deja de observar 5 segundos después de salir: girar el celular tarda menos.
private val WhileVisible = SharingStarted.WhileSubscribed(5_000)

/** Qué muestra la pantalla principal. */
@HiltViewModel
class MainViewModel @Inject constructor(
    positions: ReadingPositionRepository,
    folders: WatchedFolderRepository,
    scanner: FolderScanner,
    review: ReviewRepository,
    series: SeriesRepository,
    spines: SpineColorRepository,
    private val shelfSettings: ShelfSettingsRepository,
    private val folderChooser: FolderChooser,
    private val voiceSettings: VoiceSettingsRepository
) : ViewModel() {
    val content: StateFlow<MainContent> =
        combine(
            folders.folders,
            review.pending,
            review.suggestionCount,
            scanner.progress
        ) { all, pending, suggestionCount, progress ->
            mainContent(all, pending.size, suggestionCount, progress)
        }.withoutFlicker()
            .stateIn(viewModelScope, WhileVisible, MainContent.Loading)

    // No se recuerdan al cerrar la app: parecería que faltan libros.
    private val filters = MutableStateFlow(ShelfFilters())

    /** Es `null` mientras se lee de la base de datos. */
    val shelf: StateFlow<ShelfUiState?> =
        combine(series.shelf, shelfSettings.settings, filters, ::shelfUiState)
            // Ordenar una colección grande no debe trabar la pantalla.
            .flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, WhileVisible, null)

    private val _folderResult = MutableStateFlow<AddFolderResult?>(null)

    /** Qué pasó con la última carpeta elegida, hasta que se muestre. */
    val folderResult: StateFlow<AddFolderResult?> = _folderResult.asStateFlow()

    init {
        viewModelScope.launch { positions.moveLegacyPositions() }
        viewModelScope.launch { spines.fillMissing() }
    }

    fun setFilters(new: ShelfFilters) {
        filters.value = new
    }

    fun setView(view: ShelfView) {
        viewModelScope.launch { shelfSettings.setView(view) }
    }

    fun setOrder(order: ShelfOrder) {
        viewModelScope.launch { shelfSettings.setOrder(order) }
    }

    fun setShowSpines(show: Boolean) {
        viewModelScope.launch { shelfSettings.setShowSpines(show) }
    }

    fun onFolderPicked(treeUri: String) {
        viewModelScope.launch { _folderResult.value = folderChooser.add(treeUri) }
    }

    fun onFolderResultShown() {
        _folderResult.value = null
    }

    /** Libro que lee la voz, para abrirlo al tocar la notificación. */
    suspend fun voiceBookUri(): String? = voiceSettings.bookUri()
}
