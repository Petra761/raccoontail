package app.raccoontail.settings

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.backup.BackupStatus
import app.raccoontail.data.backup.BackupRepository
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.folders.FolderScans
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Cómo va "Buscar libros nuevos ahora". */
sealed interface SearchStatus {
    data object NotStarted : SearchStatus

    data object Searching : SearchStatus

    data class Finished(val newBookCount: Int) : SearchStatus

    data object Failed : SearchStatus
}

@HiltViewModel
class SettingsViewModel @Inject constructor(
    folders: WatchedFolderRepository,
    review: ReviewRepository,
    backups: BackupRepository,
    private val folderScans: FolderScans
) : ViewModel() {
    /** Las carpetas. Es `null` mientras se leen de la base de datos. */
    val folders: StateFlow<List<WatchedFolder>?> =
        folders.folders.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Los archivos ignorados. Es `null` mientras se leen de la base de datos. */
    val ignored: StateFlow<List<IgnoredFile>?> =
        review.ignored.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** El último respaldo. Es `null` mientras se lee. */
    val backup: StateFlow<BackupStatus?> =
        backups.lastBackup
            .map(::BackupStatus)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _search = MutableStateFlow<SearchStatus>(SearchStatus.NotStarted)
    val search: StateFlow<SearchStatus> = _search.asStateFlow()

    fun onSearchNow() {
        if (_search.value == SearchStatus.Searching) return
        _search.value = SearchStatus.Searching
        viewModelScope.launch {
            val newBookCount = folderScans.scanNow()
            _search.value =
                if (newBookCount == null) {
                    SearchStatus.Failed
                } else {
                    SearchStatus.Finished(newBookCount)
                }
        }
    }
}
