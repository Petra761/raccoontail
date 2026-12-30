package app.raccoontail.review

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.catalog.Identification
import app.raccoontail.data.catalog.IdentifyRepository
import app.raccoontail.data.review.Approval
import app.raccoontail.data.review.ApprovalRepository
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.importing.BookImporter
import app.raccoontail.importing.FullCovers
import app.raccoontail.importing.ImportProgress
import app.raccoontail.importing.LookupScheduler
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

    data class Identified(val identification: Identification) : ReviewMessage

    data class SuggestionDismissed(val seriesId: Long) : ReviewMessage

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
    private val identify: IdentifyRepository,
    private val fullCovers: FullCovers,
    importer: BookImporter,
    lookups: LookupScheduler
) : ViewModel() {
    /** Es `null` mientras se leen de la base de datos. */
    val entries: StateFlow<List<ReviewEntry>?> =
        review.entries.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** Las cajas de la lista, que tardan un momento en irse. */
    val boxes = ReviewBoxes()

    val importProgress: StateFlow<ImportProgress?> = importer.progress

    /** Si ahora mismo se está preguntando a los catálogos. */
    val isLookingUp: StateFlow<Boolean> =
        lookups.isRunning.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), false)

    private val _message = MutableStateFlow<ReviewMessage?>(null)

    /** El aviso que falta por mostrar. */
    val message: StateFlow<ReviewMessage?> = _message.asStateFlow()

    private val _replacing = MutableStateFlow(false)

    /** Reemplazar tarda: abre el libro nuevo para encontrar la misma página. */
    val replacing: StateFlow<Boolean> = _replacing.asStateFlow()

    /** @param showsMove si los libros saltan de su caja, o ya se vio en otra pantalla. */
    fun approve(books: List<PendingBook>, showsMove: Boolean = true) {
        if (showsMove) boxes.expect(books.map { it.fileId }, BoxMove.JUMP)
        viewModelScope.launch { showApproved(approvals.approve(books.map { it.fileId })) }
    }

    fun addToVolume(entry: ReviewEntry.SameVolume) {
        boxes.expect(entry, BoxMove.JUMP)
        viewModelScope.launch {
            showApproved(approvals.addToVolume(entry.book.fileId, entry.volume.id))
        }
    }

    fun replace(entry: ReviewEntry.SameVolume) {
        if (_replacing.value) return
        _replacing.value = true
        boxes.expect(entry, BoxMove.SWAP)
        viewModelScope.launch {
            try {
                val replaced =
                    approvals.replace(entry.book.fileId, entry.current.fileId, entry.volume.id)
                if (!replaced) boxes.forget(entry)
                _message.value =
                    if (replaced) ReviewMessage.Replaced else ReviewMessage.NotReplaced
            } finally {
                _replacing.value = false
            }
        }
    }

    /** Pone el libro en un tomo cuyo archivo no se encuentra, en el mismo punto. */
    fun useForMissing(entry: ReviewEntry.SameVolume) {
        if (_replacing.value) return
        _replacing.value = true
        boxes.expect(entry, BoxMove.JUMP)
        viewModelScope.launch {
            try {
                val approval = approvals.useForMissing(entry.book.fileId, entry.volume.id)
                if (approval == null) {
                    boxes.forget(entry)
                    _message.value = ReviewMessage.NotReplaced
                } else {
                    showApproved(approval)
                }
            } finally {
                _replacing.value = false
            }
            fullCovers.load()
        }
    }

    fun ignore(book: PendingBook) {
        boxes.expect(listOf(book.fileId), BoxMove.DROP)
        viewModelScope.launch {
            review.ignore(book.fileId)
            _message.value = ReviewMessage.Ignored(book.fileId)
        }
    }

    private var isIdentifying = false

    /** Avisa con [onDone] de cómo quedó, o con `null` si la serie ya no estaba. */
    fun identifySeries(
        seriesId: Long,
        entryId: Long,
        title: String,
        onDone: (Identification?) -> Unit = {}
    ) = identify(onDone) { identify.identifySeries(seriesId, entryId, title) }

    /** Como [identifySeries], pero solo con un tomo: los demás se quedan donde están. */
    fun identifyVolume(
        volumeId: Long,
        entryId: Long,
        title: String,
        number: Double?,
        onDone: (Identification?) -> Unit
    ) = identify(onDone) { identify.identifyVolume(volumeId, entryId, title, number) }

    private fun identify(
        onDone: (Identification?) -> Unit,
        identifyIt: suspend () -> Identification?
    ) {
        // Con dos toques seguidos, "Deshacer" volvería a la mitad del cambio.
        if (isIdentifying) return
        isIdentifying = true
        viewModelScope.launch {
            try {
                val identification = identifyIt()
                if (identification != null) {
                    _message.value = ReviewMessage.Identified(identification)
                }
                onDone(identification)
            } finally {
                isIdentifying = false
            }
        }
    }

    fun acceptSuggestion(suggestion: ReviewEntry.Suggestion) {
        val entryId = suggestion.entryId ?: return
        val title = suggestion.workTitle ?: return
        boxes.expect(suggestion, BoxMove.JUMP)
        identifySeries(suggestion.seriesId, entryId, title)
    }

    fun dismissSuggestion(suggestion: ReviewEntry.Suggestion) {
        boxes.expect(suggestion, BoxMove.CLOSE)
        viewModelScope.launch {
            identify.dismissSuggestion(suggestion.seriesId)
            _message.value = ReviewMessage.SuggestionDismissed(suggestion.seriesId)
        }
    }

    fun undo(message: ReviewMessage) {
        viewModelScope.launch {
            when (message) {
                is ReviewMessage.Approved -> approvals.undo(message.approval)

                is ReviewMessage.Ignored -> review.restore(message.fileId)

                is ReviewMessage.Identified -> identify.undo(message.identification)

                is ReviewMessage.SuggestionDismissed ->
                    identify.restoreSuggestion(message.seriesId)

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
