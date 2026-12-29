package app.raccoontail.edit

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.CoverColors
import app.raccoontail.data.series.CoverColorsRepository
import app.raccoontail.domain.PendingBook
import app.raccoontail.identify.inOrderOf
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
    @Assisted known: List<PendingBook>?,
    private val review: ReviewRepository,
    private val coverColors: CoverColorsRepository
) : ViewModel() {
    private val _books = MutableStateFlow(known)

    /** Los libros que se corrigen. Es `null` mientras se leen de la base de datos. */
    val books: StateFlow<List<PendingBook>?> = _books.asStateFlow()

    private val _colors = MutableStateFlow<CoverColors?>(null)

    /** Los de la primera portada, o `null` si ningún libro tiene. */
    val colors: StateFlow<CoverColors?> = _colors.asStateFlow()

    init {
        viewModelScope.launch {
            val books = review.pending.first().inOrderOf(fileIds)
            _colors.value =
                books.firstNotNullOfOrNull { it.coverPath }?.let { coverColors.colorsOf(it) }
            _books.value = books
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
        /** @param known los libros, si ya se conocen, para no esperar a la base de datos. */
        fun create(fileIds: List<Long>, known: List<PendingBook>?): EditBooksViewModel
    }
}
