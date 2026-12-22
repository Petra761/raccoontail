package app.raccoontail.folders

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.folders.WatchedFolderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Las carpetas vigiladas y lo que se puede hacer con ellas. */
@HiltViewModel
class FoldersViewModel @Inject constructor(
    repository: WatchedFolderRepository,
    private val folderChooser: FolderChooser
) : ViewModel() {
    /** Es `null` mientras se leen de la base de datos. */
    val folders: StateFlow<List<WatchedFolder>?> =
        repository.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _result = MutableStateFlow<AddFolderResult?>(null)

    /** Qué pasó con la última carpeta elegida, hasta que se muestre. */
    val result: StateFlow<AddFolderResult?> = _result.asStateFlow()

    fun onFolderPicked(treeUri: String) {
        viewModelScope.launch { _result.value = folderChooser.add(treeUri) }
    }

    /** Se eligió [treeUri] para una carpeta que se había quedado sin acceso. */
    fun onFolderPickedAgain(folderId: Long, treeUri: String) {
        viewModelScope.launch { _result.value = folderChooser.chooseAgain(folderId, treeUri) }
    }

    fun onRemove(folder: WatchedFolder) {
        viewModelScope.launch { folderChooser.remove(folder) }
    }

    fun onResultShown() {
        _result.value = null
    }
}
