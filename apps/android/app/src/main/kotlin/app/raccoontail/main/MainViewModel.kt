package app.raccoontail.main

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.reading.LastBook
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.voice.VoiceSettingsRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.stateIn

/** Qué libro se puede abrir desde la pantalla principal y desde la notificación. */
@HiltViewModel
class MainViewModel @Inject constructor(
    positions: ReadingPositionRepository,
    private val voiceSettings: VoiceSettingsRepository
) : ViewModel() {
    /** Libro de "Seguir leyendo". Es `null` si aún no se ha leído ninguno. */
    val lastBook: StateFlow<LastBook?> =
        positions.lastBook.stateIn(
            scope = viewModelScope,
            // Deja de observar 5 segundos después de salir: girar el celular tarda menos.
            started = SharingStarted.WhileSubscribed(5_000),
            initialValue = null
        )

    /** Libro que lee la voz, para abrirlo al tocar la notificación. */
    suspend fun voiceBookUri(): String? = voiceSettings.bookUri()
}
