package app.raccoontail.backup

import android.database.SQLException
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.backup.BackupReadResult
import app.raccoontail.data.backup.BackupRepository
import app.raccoontail.data.backup.LastBackup
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.MergeSummary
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

/** El último respaldo, si se hizo alguno. Sirve para distinguirlo de "aún no se sabe". */
data class BackupStatus(val last: LastBackup?)

/** Lo que se está haciendo. Mientras tanto no se puede pedir otra cosa. */
enum class BackupWork {
    SAVING,
    READING,
    ADDING
}

/** Lo que hay que preguntar o explicar del archivo elegido. */
sealed interface BackupDialog {
    data class Confirm(val backup: Backup, val summary: MergeSummary) : BackupDialog

    data class NotABackup(val fileName: String) : BackupDialog

    /** Lo hizo una versión de la app más nueva que esta. */
    data class TooNew(val fileName: String) : BackupDialog

    data class Unreadable(val fileName: String) : BackupDialog
}

/** Cómo acabó, para contarlo. */
enum class BackupResult {
    SAVED,
    NOT_SAVED,
    ADDED,
    NOT_ADDED
}

/** Hacer un respaldo y usar otro. Lo usan la pantalla Respaldo y la primera vez. */
@HiltViewModel
class BackupViewModel @Inject constructor(
    private val backups: BackupRepository,
    private val looseFiles: LooseFiles,
    private val folderScans: FolderScans
) : ViewModel() {
    /** Es `null` mientras se lee. */
    val status: StateFlow<BackupStatus?> =
        backups.lastBackup
            .map(::BackupStatus)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    private val _work = MutableStateFlow<BackupWork?>(null)
    val work: StateFlow<BackupWork?> = _work.asStateFlow()

    private val _dialog = MutableStateFlow<BackupDialog?>(null)
    val dialog: StateFlow<BackupDialog?> = _dialog.asStateFlow()

    private val _result = MutableStateFlow<BackupResult?>(null)

    /** Lo último que acabó, hasta que se cuente. */
    val result: StateFlow<BackupResult?> = _result.asStateFlow()

    /** Guarda el respaldo en [uri], el archivo que se acaba de crear. */
    fun save(uri: String) = work(BackupWork.SAVING) {
        _result.value = if (backups.saveTo(uri)) BackupResult.SAVED else BackupResult.NOT_SAVED
    }

    /** Lee el archivo elegido y pregunta antes de tocar nada. */
    fun read(uri: String) = work(BackupWork.READING) {
        _dialog.value =
            when (val read = backups.read(uri)) {
                is BackupReadResult.Read ->
                    BackupDialog.Confirm(read.backup, backups.summarize(read.backup))

                BackupReadResult.NotABackup -> BackupDialog.NotABackup(looseFiles.nameOf(uri))

                BackupReadResult.TooNew -> BackupDialog.TooNew(looseFiles.nameOf(uri))

                BackupReadResult.Unreadable -> BackupDialog.Unreadable(looseFiles.nameOf(uri))
            }
    }

    fun add(backup: Backup, withSettings: Boolean) {
        closeDialog()
        work(BackupWork.ADDING) {
            _result.value =
                try {
                    backups.add(backup, withSettings)
                    // Los archivos pueden estar ya en una carpeta, y las portadas completas en
                    // el catálogo.
                    folderScans.scanSoon()
                    BackupResult.ADDED
                } catch (_: SQLException) {
                    // El celular sin espacio, por ejemplo. No se guardó nada.
                    BackupResult.NOT_ADDED
                }
        }
    }

    fun closeDialog() {
        _dialog.value = null
    }

    fun onResultShown() {
        _result.value = null
    }

    private fun work(kind: BackupWork, block: suspend () -> Unit) {
        if (_work.value != null) return
        _work.value = kind
        viewModelScope.launch {
            try {
                block()
            } finally {
                _work.value = null
            }
        }
    }
}
