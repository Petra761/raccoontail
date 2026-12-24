package app.raccoontail.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.reading.LastBook
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.data.voice.VoiceSettingsRepository
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.titleKey
import app.raccoontail.folders.AddFolderResult
import app.raccoontail.folders.FolderChooser
import app.raccoontail.folders.FolderScanner
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

// Deja de observar 5 segundos después de salir: girar el celular tarda menos.
private val WhileVisible = SharingStarted.WhileSubscribed(5_000)

/** Qué muestra la pantalla principal y qué libro se puede abrir desde ella. */
@HiltViewModel
class MainViewModel @Inject constructor(
    positions: ReadingPositionRepository,
    folders: WatchedFolderRepository,
    scanner: FolderScanner,
    review: ReviewRepository,
    series: SeriesRepository,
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

    /** Libro de "Seguir leyendo". Es `null` si aún no se ha leído ninguno. */
    val lastBook: StateFlow<LastBook?> =
        positions.lastBook.stateIn(viewModelScope, WhileVisible, null)

    /** Las series aprobadas, por título. */
    val shelf: StateFlow<List<ShelfSeries>> =
        series.shelf
            .map { all -> all.sortedBy { titleKey(it.title) } }
            .stateIn(viewModelScope, WhileVisible, emptyList())

    private val _folderResult = MutableStateFlow<AddFolderResult?>(null)

    /** Qué pasó con la última carpeta elegida, hasta que se muestre. */
    val folderResult: StateFlow<AddFolderResult?> = _folderResult.asStateFlow()

    fun onFolderPicked(treeUri: String) {
        viewModelScope.launch { _folderResult.value = folderChooser.add(treeUri) }
    }

    fun onFolderResultShown() {
        _folderResult.value = null
    }

    /** Libro que lee la voz, para abrirlo al tocar la notificación. */
    suspend fun voiceBookUri(): String? = voiceSettings.bookUri()
}
