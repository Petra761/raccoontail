package app.raccoontail.volume

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.reading.StatusChange
import app.raccoontail.data.series.FileLocation
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.VolumeToOpen
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Lo que se abre encima de la pantalla al tocar un tomo. */
sealed interface VolumeDialog {
    /** @property fromShelf se abrió desde el estante, y no desde la ficha de la serie. */
    data class Menu(val series: ShelfSeries, val volume: ShelfVolume, val fromShelf: Boolean) :
        VolumeDialog

    /** El tomo tiene varios archivos: el usuario elige cuál leer. */
    data class ChooseFile(val files: List<ShelfFile>, val suggested: ShelfFile) : VolumeDialog

    /** El archivo ya no está en [location]. */
    data class Missing(val location: FileLocation) : VolumeDialog

    data class FileInfo(val locations: List<FileLocation>) : VolumeDialog
}

/** Un cambio de estado que se puede deshacer. */
sealed interface StatusMessage {
    val change: StatusChange

    data class OneVolume(
        val series: ShelfSeries,
        val volume: ShelfVolume,
        val status: ReadingStatus,
        override val change: StatusChange
    ) : StatusMessage

    data class SeveralFinished(override val change: StatusChange) : StatusMessage
}

/** Lo que se puede hacer con un tomo. Uno para toda la app: lo usan el estante y la ficha. */
@HiltViewModel
class VolumeActionsViewModel @Inject constructor(
    private val repository: SeriesRepository,
    private val statuses: ReadingStatusRepository
) : ViewModel() {
    private val _dialog = MutableStateFlow<VolumeDialog?>(null)
    val dialog: StateFlow<VolumeDialog?> = _dialog.asStateFlow()

    private val _bookToOpen = MutableStateFlow<String?>(null)

    /** Dirección del libro que falta por abrir en el lector. */
    val bookToOpen: StateFlow<String?> = _bookToOpen.asStateFlow()

    private val _message = MutableStateFlow<StatusMessage?>(null)

    /** El aviso que falta por mostrar. */
    val message: StateFlow<StatusMessage?> = _message.asStateFlow()

    /** Abre [volume] o, si no se puede sin más, pregunta o explica por qué. */
    fun open(volume: ShelfVolume) {
        when (val toOpen = volume.toOpen()) {
            is VolumeToOpen.Open -> read(toOpen.file)

            is VolumeToOpen.Choose ->
                _dialog.value = VolumeDialog.ChooseFile(toOpen.files, toOpen.suggested)

            is VolumeToOpen.Missing -> explainMissing(volume.currentFile ?: toOpen.files.first())
        }
    }

    fun read(file: ShelfFile) {
        _dialog.value = null
        _bookToOpen.value = file.uri
    }

    fun onBookOpened() {
        _bookToOpen.value = null
    }

    fun showMenu(series: ShelfSeries, volume: ShelfVolume, fromShelf: Boolean) {
        _dialog.value = VolumeDialog.Menu(series, volume, fromShelf)
    }

    /** Elige otro archivo de [volume] aunque ya se haya leído uno. */
    fun chooseFile(volume: ShelfVolume) {
        val available = volume.availableFiles
        val current = available.find { it.fileId == volume.lastReadFileId } ?: available.first()
        _dialog.value = VolumeDialog.ChooseFile(available, current)
    }

    fun showFiles(volume: ShelfVolume) {
        viewModelScope.launch {
            val locations = volume.files.mapNotNull { repository.fileLocation(it.fileId) }
            _dialog.value = VolumeDialog.FileInfo(locations)
        }
    }

    fun closeDialog() {
        _dialog.value = null
    }

    fun setStatus(series: ShelfSeries, volume: ShelfVolume, status: ReadingStatus) =
        changeStatus({ statuses.setStatus(volume.id, status) }) { change ->
            StatusMessage.OneVolume(series, volume, status, change)
        }

    fun finishUpTo(volumeId: Long) =
        changeStatus({ statuses.finishUpTo(volumeId) }, StatusMessage::SeveralFinished)

    fun finishSeries(seriesId: Long) =
        changeStatus({ statuses.finishSeries(seriesId) }, StatusMessage::SeveralFinished)

    fun undo(message: StatusMessage) {
        viewModelScope.launch { statuses.undo(message.change) }
    }

    /** Quita [message] si no llegó otro mientras se mostraba. */
    fun onMessageShown(message: StatusMessage) {
        _message.compareAndSet(message, null)
    }

    private fun changeStatus(
        change: suspend () -> StatusChange,
        message: (StatusChange) -> StatusMessage
    ) {
        // El aviso con "Deshacer" sale por detrás de la hoja: se cierra para que se vea.
        closeDialog()
        viewModelScope.launch {
            val changed = change()
            // Vacío: ya estaba así.
            if (!changed.isEmpty) _message.value = message(changed)
        }
    }

    private fun explainMissing(file: ShelfFile) {
        viewModelScope.launch {
            val location = repository.fileLocation(file.fileId) ?: return@launch
            _dialog.value = VolumeDialog.Missing(location)
        }
    }
}

/** Los archivos que se pueden abrir. */
val ShelfVolume.availableFiles: List<ShelfFile> get() = files.filter { !it.isMissing }
