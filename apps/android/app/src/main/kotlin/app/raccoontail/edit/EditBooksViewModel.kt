package app.raccoontail.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.domain.PendingBook
import app.raccoontail.ui.parseVolume
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

@HiltViewModel(assistedFactory = EditBooksViewModel.Factory::class)
class EditBooksViewModel @AssistedInject constructor(
    @Assisted private val fileIds: List<Long>,
    private val review: ReviewRepository
) : ViewModel() {
    private val _books = MutableStateFlow<List<PendingBook>?>(null)

    /** Los libros que se corrigen. Es `null` mientras se leen de la base de datos. */
    val books: StateFlow<List<PendingBook>?> = _books.asStateFlow()

    init {
        viewModelScope.launch {
            _books.value = review.pending.first().filter { it.fileId in fileIds }
        }
    }

    /** Guarda [form] y avisa con [onSaved]. */
    fun save(form: BookForm, onSaved: () -> Unit) {
        viewModelScope.launch {
            val single = fileIds.singleOrNull()
            if (single == null) {
                review.correctAll(fileIds, form.correction)
            } else {
                review.correct(single, form.correction, parseVolume(form.volume))
            }
            onSaved()
        }
    }

    @AssistedFactory
    interface Factory {
        fun create(fileIds: List<Long>): EditBooksViewModel
    }
}
