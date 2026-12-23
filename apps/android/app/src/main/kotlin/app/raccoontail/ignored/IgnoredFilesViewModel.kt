package app.raccoontail.ignored

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.data.review.ReviewRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

@HiltViewModel
class IgnoredFilesViewModel @Inject constructor(private val review: ReviewRepository) :
    ViewModel() {
    /** Es `null` mientras se leen de la base de datos. */
    val files: StateFlow<List<IgnoredFile>?> =
        review.ignored.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun onRestore(file: IgnoredFile) {
        viewModelScope.launch { review.restore(file.fileId) }
    }
}
