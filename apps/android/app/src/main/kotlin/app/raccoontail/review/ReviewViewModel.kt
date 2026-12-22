package app.raccoontail.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.folders.NewFile
import app.raccoontail.data.folders.WatchedFolderRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

@HiltViewModel
class ReviewViewModel @Inject constructor(folders: WatchedFolderRepository) : ViewModel() {
    /** Es `null` mientras se leen de la base de datos. */
    val newFiles: StateFlow<List<NewFile>?> =
        folders.newFiles.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)
}
