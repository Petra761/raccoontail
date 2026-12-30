package app.raccoontail.volume

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.reading.StatusChange
import app.raccoontail.data.review.RelinkRepository
import app.raccoontail.data.review.RelinkResult
import app.raccoontail.data.series.CoverChange
import app.raccoontail.data.series.CoverOptions
import app.raccoontail.data.series.CoverRepository
import app.raccoontail.data.series.FileLocation
import app.raccoontail.data.series.RemoveSeriesRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.VolumeToOpen
import app.raccoontail.importing.CoverDownloads
import app.raccoontail.importing.FullCovers
import app.raccoontail.reader.VoiceControl
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Lo que se espera como mucho a que la voz se detenga. */
private val VOICE_STOPS = 2.seconds

/** Lo que se abre encima de la pantalla al tocar un tomo. */
sealed interface VolumeDialog {
    /** De qué tomo es: pone sus colores. */
    val volume: ShelfVolume

    /** @property fromShelf se abrió desde el estante, y no desde la ficha de la serie. */
    data class Menu(
        val series: ShelfSeries,
        override val volume: ShelfVolume,
        val fromShelf: Boolean
    ) : VolumeDialog

    /** El tomo tiene varios archivos: el usuario elige cuál leer. */
    data class ChooseFile(
        override val volume: ShelfVolume,
        val files: List<ShelfFile>,
        val suggested: ShelfFile
    ) : VolumeDialog

    /**
     * El archivo ya no está en [location].
     *
     * @property series la suya, para dibujar el hueco entre sus vecinos. `null` si no se sabe.
     */
    data class Missing(
        override val volume: ShelfVolume,
        val location: FileLocation,
        val series: ShelfSeries?
    ) : VolumeDialog

    /** El archivo que se eligió para un tomo sin el suyo es otro: se pregunta antes de usarlo. */
    data class OtherFile(
        override val volume: ShelfVolume,
        val series: ShelfSeries,
        val file: RelinkResult.OtherFile
    ) : VolumeDialog

    data class FileInfo(override val volume: ShelfVolume, val locations: List<FileLocation>) :
        VolumeDialog

    /** @property catalogFailed no se pudo descargar la portada del catálogo. */
    data class Cover(
        val series: ShelfSeries,
        override val volume: ShelfVolume,
        val options: CoverOptions,
        val catalogFailed: Boolean = false
    ) : VolumeDialog {
        /** La portada del catálogo existe, pero todavía no está en el celular. */
        val isDownloading: Boolean
            get() {
                val work = options.catalog ?: return false
                return !catalogFailed && work.coverPath == null && work.work.coverUrl != null
            }
    }
}

/** Lo que hay que contar después de hacer algo con un tomo. */
sealed interface VolumeMessage {
    val canUndo: Boolean
        get() = this is OneVolume || this is SeveralFinished || this is CoverChanged

    data class OneVolume(
        val series: ShelfSeries,
        val volume: ShelfVolume,
        val status: ReadingStatus,
        val change: StatusChange
    ) : VolumeMessage

    data class SeveralFinished(val change: StatusChange) : VolumeMessage

    data class CoverChanged(val change: CoverChange) : VolumeMessage

    /** La imagen elegida no se pudo abrir. No hay nada que deshacer. */
    data object ImageNotOpened : VolumeMessage

    /** Una serie quitada de la biblioteca. Ya se avisó antes de que no se puede deshacer. */
    data object SeriesRemoved : VolumeMessage

    data object SeriesNotRemoved : VolumeMessage

    /** El archivo elegido para un tomo no se puede abrir como libro. */
    data object NotABook : VolumeMessage

    /** El archivo elegido ya es de otro tomo. */
    data class OfOtherVolume(val seriesTitle: String, val volumeNumber: Double?) : VolumeMessage
}

/** Lo que se puede hacer con un tomo. Uno para toda la app: lo usan el estante y la ficha. */
@HiltViewModel
class VolumeActionsViewModel @Inject constructor(
    private val repository: SeriesRepository,
    private val statuses: ReadingStatusRepository,
    private val covers: CoverRepository,
    private val downloads: CoverDownloads,
    private val removals: RemoveSeriesRepository,
    private val relinks: RelinkRepository,
    private val fullCovers: FullCovers,
    private val voice: VoiceControl
) : ViewModel() {
    private val _dialog = MutableStateFlow<VolumeDialog?>(null)
    val dialog: StateFlow<VolumeDialog?> = _dialog.asStateFlow()

    private val _bookToOpen = MutableStateFlow<String?>(null)

    /** Dirección del libro que falta por abrir en el lector. */
    val bookToOpen: StateFlow<String?> = _bookToOpen.asStateFlow()

    private val _message = MutableStateFlow<VolumeMessage?>(null)

    /** El aviso que falta por mostrar. */
    val message: StateFlow<VolumeMessage?> = _message.asStateFlow()

    /** Abre [volume] o, si no se puede sin más, pregunta o explica por qué. */
    fun open(volume: ShelfVolume, series: ShelfSeries? = null) {
        when (val toOpen = volume.toOpen()) {
            is VolumeToOpen.Open -> read(toOpen.file)

            is VolumeToOpen.Choose ->
                _dialog.value = VolumeDialog.ChooseFile(volume, toOpen.files, toOpen.suggested)

            is VolumeToOpen.Missing ->
                explainMissing(volume, series, volume.currentFile ?: toOpen.files.first())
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
        _dialog.value = VolumeDialog.ChooseFile(volume, available, current)
    }

    fun showFiles(volume: ShelfVolume) {
        viewModelScope.launch {
            val locations = volume.files.mapNotNull { repository.fileLocation(it.fileId) }
            _dialog.value = VolumeDialog.FileInfo(volume, locations)
        }
    }

    fun closeDialog() {
        _dialog.value = null
    }

    fun setStatus(series: ShelfSeries, volume: ShelfVolume, status: ReadingStatus) =
        changeStatus({ statuses.setStatus(volume.id, status) }) { change ->
            VolumeMessage.OneVolume(series, volume, status, change)
        }

    fun finishUpTo(volumeId: Long) =
        changeStatus({ statuses.finishUpTo(volumeId) }, VolumeMessage::SeveralFinished)

    fun finishSeries(seriesId: Long) =
        changeStatus({ statuses.finishSeries(seriesId) }, VolumeMessage::SeveralFinished)

    /** Muestra las portadas que se pueden poner a [volume]. */
    fun changeCover(series: ShelfSeries, volume: ShelfVolume) {
        viewModelScope.launch {
            val options = covers.options(volume.id) ?: return@launch closeDialog()
            val dialog = VolumeDialog.Cover(series, volume, options)
            _dialog.value = dialog
            val work = options.catalog
            if (work == null || !dialog.isDownloading) return@launch

            val isFailed = downloads.withCover(work).coverPath == null
            // Se leen otra vez: si el tomo no tenía portada, ahora lleva la descargada.
            val updated =
                dialog.copy(
                    options = covers.options(volume.id) ?: options,
                    catalogFailed = isFailed
                )
            // Solo si la hoja sigue abierta.
            _dialog.compareAndSet(dialog, updated)
        }
    }

    fun chooseCover(volumeId: Long, path: String, source: CoverSource) {
        closeDialog()
        viewModelScope.launch {
            // Es null si ya llevaba esa.
            val change = covers.choose(volumeId, path, source) ?: return@launch
            _message.value = VolumeMessage.CoverChanged(change)
        }
    }

    /** Pone una copia de la imagen [imageUri], elegida en el celular. */
    fun chooseImage(volumeId: Long, imageUri: String) {
        closeDialog()
        viewModelScope.launch {
            val change = covers.chooseImage(volumeId, imageUri)
            _message.value =
                change?.let(VolumeMessage::CoverChanged) ?: VolumeMessage.ImageNotOpened
        }
    }

    /** Quita [series] de la biblioteca y llama a [onRemoved], salvo que algo falle. */
    fun removeSeries(series: ShelfSeries, onRemoved: () -> Unit) {
        viewModelScope.launch {
            stopVoiceIn(series)
            val isRemoved =
                try {
                    removals.remove(series.id)
                } catch (_: SQLException) {
                    // El celular sin espacio, por ejemplo. No se borró nada.
                    false
                }
            if (isRemoved) onRemoved()
            _message.value =
                if (isRemoved) VolumeMessage.SeriesRemoved else VolumeMessage.SeriesNotRemoved
        }
    }

    /** Si la voz lee [series], la detiene y espera a que guarde lo suyo. */
    private suspend fun stopVoiceIn(series: ShelfSeries) {
        val bookUri = voice.state.value.bookUri ?: return
        if (repository.observeBook(bookUri).first()?.series?.id != series.id) return
        voice.stop()
        withTimeoutOrNull(VOICE_STOPS) { voice.state.first { it.bookUri == null } }
    }

    /**
     * Enlaza el tomo [volumeId] con el archivo [uri], que eligió el usuario, y lo abre donde se
     * quedó. Si no es el que tenía, pregunta.
     */
    fun relink(volumeId: Long, uri: String) {
        closeDialog()
        viewModelScope.launch {
            when (val result = relinks.relink(volumeId, uri)) {
                RelinkResult.Linked -> openRelinked(volumeId)

                is RelinkResult.OtherFile -> {
                    val series = seriesOf(volumeId) ?: return@launch
                    val volume = series.volumes.first { it.id == volumeId }
                    _dialog.value = VolumeDialog.OtherFile(volume, series, result)
                }

                is RelinkResult.OfOtherVolume ->
                    _message.value =
                        VolumeMessage.OfOtherVolume(result.seriesTitle, result.volumeNumber)

                RelinkResult.NotABook -> _message.value = VolumeMessage.NotABook
            }
        }
    }

    /** Usa otro archivo en un tomo sin el suyo, en el mismo punto, y lo abre. */
    fun useOtherFile(volumeId: Long, uri: String) {
        closeDialog()
        viewModelScope.launch {
            if (relinks.useOtherFile(volumeId, uri)) {
                openRelinked(volumeId)
            } else {
                _message.value = VolumeMessage.NotABook
            }
        }
    }

    /** Lo que se quería era leerlo: se abre sin que haya que tocarlo otra vez. */
    private suspend fun openRelinked(volumeId: Long) {
        val series = seriesOf(volumeId) ?: return
        open(series.volumes.first { it.id == volumeId }, series)
        fullCovers.load()
    }

    private suspend fun seriesOf(volumeId: Long): ShelfSeries? =
        repository.shelf.first().find { series -> series.volumes.any { it.id == volumeId } }

    override fun onCleared() = voice.disconnect()

    fun undo(message: VolumeMessage) {
        viewModelScope.launch {
            when (message) {
                is VolumeMessage.OneVolume -> statuses.undo(message.change)

                is VolumeMessage.SeveralFinished -> statuses.undo(message.change)

                is VolumeMessage.CoverChanged -> covers.undo(message.change)

                VolumeMessage.ImageNotOpened,
                VolumeMessage.SeriesRemoved,
                VolumeMessage.SeriesNotRemoved,
                VolumeMessage.NotABook,
                is VolumeMessage.OfOtherVolume -> Unit
            }
        }
    }

    /** Quita [message] si no llegó otro mientras se mostraba. */
    fun onMessageShown(message: VolumeMessage) {
        _message.compareAndSet(message, null)
    }

    private fun changeStatus(
        change: suspend () -> StatusChange,
        message: (StatusChange) -> VolumeMessage
    ) {
        // El aviso con "Deshacer" sale por detrás de la hoja: se cierra para que se vea.
        closeDialog()
        viewModelScope.launch {
            val changed = change()
            // Vacío: ya estaba así.
            if (!changed.isEmpty) _message.value = message(changed)
        }
    }

    private fun explainMissing(volume: ShelfVolume, series: ShelfSeries?, file: ShelfFile) {
        viewModelScope.launch {
            val location = repository.fileLocation(file.fileId) ?: return@launch
            _dialog.value = VolumeDialog.Missing(volume, location, series)
        }
    }
}
