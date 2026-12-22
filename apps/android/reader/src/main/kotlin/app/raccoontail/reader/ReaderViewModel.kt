package app.raccoontail.reader

import android.content.ComponentName
import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookError
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.book.TocEntry
import app.raccoontail.data.book.currentEntryIndex
import app.raccoontail.data.book.tableOfContentsEntries
import app.raccoontail.data.reading.LastBook
import app.raccoontail.data.reading.ReadingPositionRepository
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref
import org.readium.r2.shared.util.Url

/** Lo que muestra la pantalla del lector en cada momento. */
internal sealed interface ReaderUiState {
    data object Loading : ReaderUiState

    data class Failed(val error: OpenBookError) : ReaderUiState

    data class Reading(
        val publication: Publication,
        val title: String,
        val toc: List<TocEntry>,
        /** Página que se está viendo. Es `null` si el libro se abre por primera vez. */
        val locator: Locator?,
        /** Página en la que se estaba antes de saltar a otra parte del libro. */
        val returnTo: Locator? = null,
        /** Nota abierta sobre la página. */
        val note: BookNote? = null,
        /** La voz, si está leyendo este libro. */
        val voice: VoiceState? = null,
        /** Las páginas van detrás de la voz. Es `false` mientras se hojea. */
        val followingVoice: Boolean = true,
        /** Por qué se apagó la voz, hasta que se cierra el aviso. */
        val voiceFailure: VoiceFailure? = null
    ) : ReaderUiState {
        /** Avance en todo el libro, de 0 a 1. */
        val progress: Float get() = locator?.locations?.totalProgression?.toFloat() ?: 0f

        /** Capítulo actual, como posición dentro de [toc]. */
        val currentTocIndex: Int? get() = locator?.let(::tocIndexAt)

        /** Nombre del capítulo que lee la voz. */
        val voiceChapter: String?
            get() = voice?.sentence?.let(::tocIndexAt)?.let { index -> toc[index].title }

        private fun tocIndexAt(locator: Locator): Int? =
            currentEntryIndex(toc, publication.readingOrder.indexOfFirstWithHref(locator.href))
    }
}

/** Texto de una nota y el sitio del libro donde está. */
internal data class BookNote(val text: String, val target: Url)

/**
 * Páginas que hay que pasar tras un salto para dar por hecho que se sigue leyendo en
 * el sitio nuevo y quitar el botón de volver.
 */
internal const val PAGES_BEFORE_FORGETTING = 5

/**
 * Abre el libro, recuerda por dónde va y guarda la posición en cada cambio de página.
 * Sobrevive a girar el celular, así que el libro no se vuelve a abrir.
 */
internal class ReaderViewModel(
    private val bookUri: String,
    private val bookOpener: BookOpener,
    private val positions: ReadingPositionRepository,
    private val voice: VoiceControl
) : ViewModel() {
    private val _uiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    /** Páginas pasadas desde el último salto. */
    private var pagesSinceJump = 0

    init {
        viewModelScope.launch { openBook() }
        viewModelScope.launch {
            voice.failures.collect { failure -> updateReading { it.copy(voiceFailure = failure) } }
        }
    }

    private suspend fun openBook() {
        // La posición se lee antes de mostrar nada: el libro aparece ya en su página.
        val savedLocator = positions.position(bookUri)?.toLocator()
        val savedReturnTo = positions.returnPosition(bookUri)?.toLocator()

        when (val result = bookOpener.open(bookUri.toUri())) {
            is OpenBookResult.Failed -> _uiState.value = ReaderUiState.Failed(result.error)

            is OpenBookResult.Opened -> {
                val publication = result.publication
                val title = publication.metadata.title.orEmpty()
                _uiState.value =
                    ReaderUiState.Reading(
                        publication = publication,
                        title = title,
                        toc = publication.tableOfContentsEntries(),
                        locator = savedLocator,
                        returnTo = savedReturnTo
                    )
                viewModelScope.launch { voice.state.collect(::onVoiceChanged) }
                positions.saveLastBook(LastBook(uri = bookUri, title = title))
            }
        }
    }

    /** El lector avisa aquí cada vez que cambia la página. */
    fun onPageChanged(locator: Locator) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = state.copy(locator = locator)
        // Con la voz encendida, la posición del libro es la suya y la guarda el servicio.
        if (state.voice != null) return
        savePage(locator)

        if (state.returnTo != null) {
            pagesSinceJump++
            if (pagesSinceJump >= PAGES_BEFORE_FORGETTING) setReturnTo(null)
        }
    }

    /** Se llama justo antes de saltar a otra parte del libro. */
    fun onJump() {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        if (state.voice != null) {
            // Para volver está "Ir a la voz".
            onBrowsed()
            return
        }
        pagesSinceJump = 0
        // Tras varios saltos seguidos se vuelve a donde se leía, no al salto anterior.
        if (state.returnTo == null) setReturnTo(state.locator)
    }

    /** Se volvió a la página anterior: ya no hay salto que deshacer. */
    fun onReturned() = setReturnTo(null)

    /**
     * Si [target] es una nota, la abre sobre la página y devuelve `true`. [footnote] es
     * su contenido cuando Readium ya la reconoció.
     */
    suspend fun showNote(target: Url, footnote: String?): Boolean {
        val state = _uiState.value as? ReaderUiState.Reading ?: return false
        val from = state.locator?.href ?: return false
        val text = state.publication.findNote(target, from) ?: footnote ?: return false
        setNote(BookNote(text = text, target = target))
        return true
    }

    fun onNoteClosed() = setNote(null)

    private fun setNote(note: BookNote?) = updateReading { it.copy(note = note) }

    /** Lee en voz alta desde [from]: "Escuchar" y "Leer desde aquí". */
    fun onListen(from: Locator?) {
        updateReading { it.copy(followingVoice = true, voiceFailure = null) }
        voice.open(bookUri, from)
    }

    fun onPlayPause() = voice.playPause()

    fun onNextVoiceSpeed() = voice.nextSpeed()

    fun onStopVoice() = voice.stop()

    /** Se pasó página a mano: la voz sigue donde iba y las páginas dejan de seguirla. */
    fun onBrowsed() = updateReading { state ->
        if (state.voice == null) state else state.copy(followingVoice = false)
    }

    /** "Ir a la voz": las páginas vuelven a seguirla. */
    fun onGoToVoice() = updateReading { it.copy(followingVoice = true) }

    fun onVoiceFailureClosed() = updateReading { it.copy(voiceFailure = null) }

    private fun onVoiceChanged(newVoice: VoiceState) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        val voice = newVoice.takeIf { it.bookUri == bookUri }
        _uiState.value =
            state.copy(
                voice = voice,
                // La próxima vez que suene, las páginas la siguen desde el principio.
                followingVoice = voice == null || state.followingVoice
            )
        // Al apagarse, la posición del libro vuelve a ser la de la página.
        if (voice == null && state.voice != null) state.locator?.let(::savePage)
    }

    private fun savePage(locator: Locator) =
        save { positions.savePosition(bookUri, locator.toJSON().toString()) }

    private fun updateReading(change: (ReaderUiState.Reading) -> ReaderUiState.Reading) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = change(state)
    }

    private fun setReturnTo(locator: Locator?) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = state.copy(returnTo = locator)
        save { positions.saveReturnPosition(bookUri, locator?.toJSON()?.toString()) }
    }

    /** NonCancellable: termina de guardar aunque se salga del lector enseguida. */
    private fun save(block: suspend () -> Unit) {
        viewModelScope.launch { withContext(NonCancellable) { block() } }
    }

    /** Android la llama al salir del lector: se cierra el archivo. La voz sigue. */
    override fun onCleared() {
        voice.disconnect()
        (_uiState.value as? ReaderUiState.Reading)?.publication?.close()
    }

    companion object {
        /** Indica a Android cómo crear este ViewModel, que necesita saber qué libro abrir. */
        fun factory(
            context: Context,
            bookUri: String,
            voiceService: ComponentName
        ): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer {
                    ReaderViewModel(
                        bookUri = bookUri,
                        bookOpener = BookOpener(appContext),
                        positions = ReadingPositionRepository.create(appContext),
                        voice = MediaVoiceControl(appContext, voiceService)
                    )
                }
            }
        }
    }
}

/** Si el texto guardado no se entiende, el libro se abre desde el principio. */
internal fun String.toLocator(): Locator? =
    runCatching { Locator.fromJSON(JSONObject(this)) }.getOrNull()
