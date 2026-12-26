package app.raccoontail.player

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.series.BookLabel
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.reader.VoiceControl
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.transformLatest

/**
 * Lo que muestra el mini reproductor.
 *
 * @property label serie y tomo, o `null` si la app no conoce el archivo.
 * @property loading la voz se está preparando: aún no suena.
 */
data class MiniPlayerState(
    val bookUri: String,
    val label: BookLabel?,
    val loading: Boolean,
    val playing: Boolean
)

/** Maneja la voz desde fuera del lector. Uno para toda la app. */
@HiltViewModel
class MiniPlayerViewModel @Inject constructor(
    private val voice: VoiceControl,
    private val series: SeriesRepository
) : ViewModel() {
    /** Es `null` si la voz está detenida. */
    val state: StateFlow<MiniPlayerState?> =
        combine(voice.state, bookLabels()) { voice, labelled ->
            val bookUri = voice.bookUri ?: return@combine null
            MiniPlayerState(
                bookUri = bookUri,
                // Al cambiar de libro, el nombre nuevo puede tardar un instante.
                label = labelled?.label?.takeIf { labelled.bookUri == bookUri },
                loading = voice.loading,
                playing = voice.playing
            )
        }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    /** El nombre del libro que se lee. Solo se busca al cambiar de libro, no en cada frase. */
    @OptIn(ExperimentalCoroutinesApi::class)
    private fun bookLabels(): Flow<LabelledBook?> = voice.state
        .map { it.bookUri }
        .distinctUntilChanged()
        .transformLatest { bookUri ->
            // Los botones no esperan al nombre.
            emit(null)
            if (bookUri != null) emit(LabelledBook(bookUri, series.bookLabel(bookUri)))
        }

    fun playPause() = voice.playPause()

    fun stop() = voice.stop()

    override fun onCleared() = voice.disconnect()

    private class LabelledBook(val bookUri: String, val label: BookLabel?)
}
