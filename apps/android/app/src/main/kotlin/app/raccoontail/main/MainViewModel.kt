package app.raccoontail.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.reading.LastBook
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.voice.VoiceSettingsRepository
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
    private val folderChooser: FolderChooser,
    private val voiceSettings: VoiceSettingsRepository
) : ViewModel() {
    val content: StateFlow<MainContent> =
        combine(folders.folders, folders.newFiles, scanner.progress) { all, newFiles, progress ->
            mainContent(all, newFiles.size, progress)
        }.withoutFlicker()
            .stateIn(viewModelScope, WhileVisible, MainContent.Loading)

    /** Libro de "Seguir leyendo". Es `null` si aún no se ha leído ninguno. */
    val lastBook: StateFlow<LastBook?> =
        positions.lastBook.stateIn(viewModelScope, WhileVisible, null)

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
