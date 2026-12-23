package app.raccoontail.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.review.Approval
import app.raccoontail.data.review.ApprovalRepository
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.importing.BookImporter
import app.raccoontail.importing.ImportProgress
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/** Qué pasó con lo último que se tocó en la revisión. */
sealed interface ReviewMessage {
    data class Approved(val approval: Approval) : ReviewMessage

    data class Ignored(val fileId: Long) : ReviewMessage

    data object Replaced : ReviewMessage

    /** El archivo nuevo no se pudo abrir y todo quedó igual. */
    data object NotReplaced : ReviewMessage
}

/**
 * La revisión de libros nuevos. La comparten la lista (V11) y el grupo (V12): así
 * "Deshacer" sigue disponible al pasar de una a otra.
 */
@HiltViewModel
class ReviewViewModel @Inject constructor(
    private val review: ReviewRepository,
    private val approvals: ApprovalRepository,
    importer: BookImporter
) : ViewModel() {
    /** Es `null` mientras se leen de la base de datos. */
    val entries: StateFlow<List<ReviewEntry>?> =
        review.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    val importProgress: StateFlow<ImportProgress?> = importer.progress

    private val _message = MutableStateFlow<ReviewMessage?>(null)

    /** El aviso que falta por mostrar. */
    val message: StateFlow<ReviewMessage?> = _message.asStateFlow()

    private val _replacing = MutableStateFlow(false)

    /** Reemplazar tarda: abre el libro nuevo para encontrar la misma página. */
    val replacing: StateFlow<Boolean> = _replacing.asStateFlow()

    fun approve(books: List<PendingBook>) {
        viewModelScope.launch { showApproved(approvals.approve(books.map { it.fileId })) }
    }

    fun addToVolume(entry: ReviewEntry.SameVolume) {
        viewModelScope.launch {
            showApproved(approvals.addToVolume(entry.book.fileId, entry.volumeId))
        }
    }

    fun replace(entry: ReviewEntry.SameVolume) {
        if (_replacing.value) return
        _replacing.value = true
        viewModelScope.launch {
            try {
                val replaced =
                    approvals.replace(entry.book.fileId, entry.current.fileId, entry.volumeId)
                _message.value =
                    if (replaced) ReviewMessage.Replaced else ReviewMessage.NotReplaced
            } finally {
                _replacing.value = false
            }
        }
    }

    fun ignore(book: PendingBook) {
        viewModelScope.launch {
            review.ignore(book.fileId)
            _message.value = ReviewMessage.Ignored(book.fileId)
        }
    }

    fun undo(message: ReviewMessage) {
        viewModelScope.launch {
            when (message) {
                is ReviewMessage.Approved -> approvals.undo(message.approval)
                is ReviewMessage.Ignored -> review.restore(message.fileId)
                ReviewMessage.Replaced, ReviewMessage.NotReplaced -> Unit
            }
        }
    }

    /** Quita [message] si no llegó otro mientras se mostraba. */
    fun onMessageShown(message: ReviewMessage) {
        _message.compareAndSet(message, null)
    }

    private fun showApproved(approval: Approval) {
        // Vacío: se tocó dos veces y ya estaba aprobado.
        if (approval.fileIds.isNotEmpty()) _message.value = ReviewMessage.Approved(approval)
    }
}
