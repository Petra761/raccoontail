package app.raccoontail.reader

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.book.BookFinder
import app.raccoontail.data.book.OpenBookError
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.book.TocEntry
import app.raccoontail.data.book.currentEntryIndex
import app.raccoontail.data.book.tableOfContentsEntries
import app.raccoontail.data.reading.Bookmark
import app.raccoontail.data.reading.BookmarkRepository
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.data.reading.ReaderSettingsRepository
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.ActiveReadingTimer
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration
import kotlin.time.TimeSource
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.indexOfFirstWithHref
import org.readium.r2.shared.publication.services.locateProgression
import org.readium.r2.shared.publication.services.positions
import org.readium.r2.shared.publication.services.positionsByReadingOrder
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
        val voiceFailure: VoiceFailure? = null,
        /** Su tomo y su serie, o `null` si no está en el estante. */
        val inLibrary: BookInLibrary? = null,
        /** Cómo quiere ver el texto el usuario. */
        val settings: ReaderSettings = ReaderSettings(),
        /** Las del libro, o `null` mientras se buscan. */
        val illustrations: List<Illustration>? = null,
        /** En el orden del libro. */
        val bookmarks: List<Bookmark> = emptyList(),
        /** Qué parte del texto se ve, o `null` mientras se mide. */
        val visiblePage: VisiblePage? = null,
        /** En qué punto del libro empieza cada archivo interno. Vacío mientras se mide. */
        val fileStarts: List<Float> = emptyList()
    ) : ReaderUiState {
        /** Las partes del libro según su índice. */
        val sections: List<BookSection> = bookSections(toc, fileStarts)

        /** Avance en todo el libro, de 0 a 1. */
        val progress: Float get() = locator?.locations?.totalProgression?.toFloat() ?: 0f

        /** Capítulo actual, como posición dentro de [toc]. */
        val currentTocIndex: Int? get() = locator?.let(::tocIndexAt)

        /** Nombre del capítulo que se está viendo. */
        val chapter: String? get() = locator?.let(::chapterAt)

        val isPageMarked: Boolean get() = visiblePage?.let { bookmarksIn(it).isNotEmpty() } ?: false

        fun chapterAt(locator: Locator): String? =
            tocIndexAt(locator)?.let { index -> toc[index].title }

        fun bookmarksIn(page: VisiblePage): List<Bookmark> =
            bookmarks.filter { page.contains(it.locator) }

        /** Nombre del capítulo que lee la voz. */
        val voiceChapter: String?
            get() = voice?.sentence?.let(::chapterAt)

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
 * Abre el libro, recuerda por dónde va y guarda la posición y el tiempo leído en cada cambio
 * de página.
 * Sobrevive a girar el celular, así que el libro no se vuelve a abrir.
 */
@HiltViewModel(assistedFactory = ReaderViewModel.Factory::class)
internal class ReaderViewModel @AssistedInject constructor(
    @Assisted private val bookUri: String,
    private val bookFinder: BookFinder,
    private val upcomingBook: UpcomingBook,
    private val positions: ReadingPositionRepository,
    private val statuses: ReadingStatusRepository,
    private val series: SeriesRepository,
    private val bookmarks: BookmarkRepository,
    private val readerSettings: ReaderSettingsRepository,
    private val voice: VoiceControl,
    timeSource: TimeSource
) : ViewModel() {
    private val _uiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    private val _isReady = MutableStateFlow(false)

    /** Ya se ve la primera página, o el aviso de que el libro no se puede abrir. */
    val isReady: StateFlow<Boolean> = _isReady.asStateFlow()

    private val saving = Mutex()

    /** Páginas pasadas desde el último salto. */
    private var pagesSinceJump = 0

    private val timer = ActiveReadingTimer(timeSource)

    /** Se pasó alguna página desde que se abrió el libro. */
    private var hasTurnedPages = false

    /** Por dónde iba la voz al saltar a otra parte. Es `null` si las páginas la siguen. */
    private var voicePlace: Locator? = null

    /** La última página del libro, mientras es la que se ve. */
    private var endPage: Locator? = null

    init {
        viewModelScope.launch { openBook() }
        viewModelScope.launch {
            voice.failures.collect { failure -> updateReading { it.copy(voiceFailure = failure) } }
        }
    }

    private suspend fun openBook() {
        // Va primero: reconoce el libro aunque llegue con otra dirección o se haya movido.
        val opened = upcomingBook.open(bookUri)
        // La posición se lee antes de mostrar nada: el libro aparece ya en su página.
        val savedLocator = positions.position(bookUri)
        val savedReturnTo = positions.returnPosition(bookUri)
        // También los colores del tomo y la apariencia: así no cambia nada a la vista.
        val library = series.observeBook(bookUri)
        val inLibrary = library.first()
        val settings = readerSettings.settings.first()

        when (val result = opened) {
            is OpenBookResult.Failed -> {
                _uiState.value = ReaderUiState.Failed(result.error)
                _isReady.value = true
            }

            is OpenBookResult.Opened -> {
                val publication = result.publication
                val title = publication.metadata.title.orEmpty()
                _uiState.value =
                    ReaderUiState.Reading(
                        publication = publication,
                        title = title,
                        toc = publication.tableOfContentsEntries(),
                        locator = savedLocator,
                        returnTo = savedReturnTo,
                        inLibrary = inLibrary,
                        settings = settings
                    )
                viewModelScope.launch {
                    library.collect { book -> updateReading { it.copy(inLibrary = book) } }
                }
                viewModelScope.launch {
                    bookmarks.observe(bookUri).collect { marks ->
                        updateReading { it.copy(bookmarks = marks) }
                    }
                }
                viewModelScope.launch { voice.state.collect(::onVoiceChanged) }
                viewModelScope.launch {
                    val starts = fileStarts(publication.positionsByReadingOrder().map { it.size })
                    updateReading { it.copy(fileStarts = starts) }
                }
                viewModelScope.launch {
                    val illustrations = publication.illustrations()
                    updateReading { it.copy(illustrations = illustrations) }
                }
                positions.saveBookDetails(bookUri, title)
            }
        }
    }

    /** La primera página ya está dibujada. */
    fun onFirstPageShown() {
        _isReady.value = true
    }

    /** El lector avisa aquí cada vez que cambia la página. */
    fun onPageChanged(locator: Locator) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = state.copy(locator = locator)
        // Con la voz encendida, la posición y el tiempo del libro son los suyos y los guarda
        // el servicio.
        if (state.voice != null) return
        savePage(locator)
    }

    /** [page] es la última página del libro, o `null` si se ve otra. */
    fun onEndShown(page: Locator?) {
        endPage = page
        // Puede llegar antes o después de onPageChanged con la misma página.
        if (isAtTheEnd()) save { statuses.finishReading(bookUri) }
    }

    /** El lector dejó de verse o se apagó la pantalla. */
    fun onHidden() {
        timer.onPaused()
        saveReadingTime()
    }

    /**
     * Se quiso pasar de la última página. Devuelve su tomo cuando ya consta si se terminó, o
     * `null` si el libro no está en la biblioteca.
     */
    suspend fun finishedVolume(): Long? {
        // La última página no se pasa: su tiempo se cuenta aquí.
        timer.onPaused()
        saveReadingTime().join()
        return (_uiState.value as? ReaderUiState.Reading)?.inLibrary?.volume?.id
    }

    /** Se llama justo antes de saltar a otra parte del libro. */
    fun onJump() {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        if (state.voice != null) {
            // Para volver está "Ir a la voz".
            voicePlace = state.voice.sentence ?: state.locator
            onBrowsed()
            return
        }
        onMoved()
        pagesSinceJump = 0
        // Tras varios saltos seguidos se vuelve a donde se leía, no al salto anterior.
        if (state.returnTo == null) setReturnTo(state.locator)
    }

    /** Se volvió a la página anterior: ya no hay salto que deshacer. */
    fun onReturned() = setReturnTo(null)

    /** Se prefiere seguir en el sitio nuevo. */
    fun onReturnDismissed() = setReturnTo(null)

    /** El sitio del libro que queda en [progress], de 0 a 1. */
    suspend fun locatorAt(progress: Float): Locator? {
        val publication =
            (_uiState.value as? ReaderUiState.Reading)?.publication ?: return null
        return publication.locateProgression(progress.toDouble())
            ?: publication.positions().lastOrNull()
    }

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

    /** Se cambió algo en la hoja de apariencia. */
    fun onSettingsChanged(settings: ReaderSettings) {
        // Se ve ya, sin esperar a que se guarde: al arrastrar una regla llegan muchos.
        updateReading { it.copy(settings = settings) }
        save { readerSettings.update { settings } }
    }

    /** Ya se sabe qué parte del texto se ve. */
    fun onPageMeasured(page: VisiblePage?) = updateReading { it.copy(visiblePage = page) }

    /**
     * Se tocó la cinta estando en [page]. Si ya estaba marcada quita todas las marcas que caen en
     * ella: con la letra más pequeña puede haber varias.
     */
    fun onRibbonTapped(page: VisiblePage) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        val locator = state.locator?.takeIf { it.href.isEquivalent(page.href) } ?: return
        updateReading { it.copy(visiblePage = page) }
        val marks = state.bookmarksIn(page)
        save {
            if (marks.isEmpty()) {
                bookmarks.add(bookUri, page.toBookmark(locator), page.label)
            } else {
                bookmarks.remove(marks)
            }
        }
    }

    fun onBookmarkDeleted(bookmark: Bookmark) {
        save { bookmarks.remove(listOf(bookmark)) }
    }

    fun onBookmarkRestored(bookmark: Bookmark) {
        save { bookmarks.restore(bookUri, listOf(bookmark)) }
    }

    /** Lee en voz alta desde [from]: "Escuchar" y "Leer desde aquí". */
    fun onListen(from: Locator?) {
        voicePlace = null
        updateReading { it.copy(followingVoice = true, voiceFailure = null) }
        voice.open(bookUri, from)
    }

    fun onPlayPause() = voice.playPause()

    fun onNextVoiceSpeed() = voice.nextSpeed()

    fun onStopVoice() = voice.stop()

    /**
     * Se pasó página a mano; [onPageChanged] llega después. Si la voz está encendida, sigue
     * donde iba y las páginas dejan de seguirla.
     */
    fun onBrowsed() {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        if (state.voice == null) {
            onMoved()
        } else {
            _uiState.value = state.copy(followingVoice = false)
        }
    }

    /**
     * El usuario está leyendo. No basta con que cambie la página: también cambia sola al
     * abrir el libro o girar el celular, cuando el texto se reparte de otra forma.
     */
    private fun onMoved() {
        timer.onTurned()
        hasTurnedPages = true
        // Antes de que llegue la página: al dejar de estar de paso, la última termina el tomo.
        val isPassingBy = (_uiState.value as? ReaderUiState.Reading)?.returnTo != null
        if (isPassingBy && ++pagesSinceJump >= PAGES_BEFORE_FORGETTING) setReturnTo(null)
    }

    /** "Ir a la voz": las páginas vuelven a seguirla. */
    fun onGoToVoice() {
        voicePlace = null
        updateReading { it.copy(followingVoice = true) }
    }

    fun onVoiceFailureClosed() = updateReading { it.copy(voiceFailure = null) }

    private suspend fun onVoiceChanged(newVoice: VoiceState) {
        // La voz pudo empezar con otra dirección del mismo libro.
        val isThisBook = newVoice.bookUri?.let { bookFinder.isSameBook(it, bookUri) } ?: false
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        val voice = newVoice.takeIf { isThisBook }
        _uiState.value =
            state.copy(
                voice = voice,
                // La próxima vez que suene, las páginas la siguen desde el principio.
                followingVoice = voice == null || state.followingVoice
            )
        // Desde aquí cuenta el tiempo la voz.
        if (voice != null && state.voice == null) onHidden()
        // Al apagarse, la posición del libro vuelve a ser la de la página.
        if (voice == null && state.voice != null) {
            // Ya no está "Ir a la voz". Quien saltó a mirar otra parte sigue de paso y puede volver.
            voicePlace?.let {
                pagesSinceJump = 0
                setReturnTo(state.voice.sentence ?: it)
            }
            voicePlace = null
            state.locator?.let(::savePage)
        }
    }

    private fun savePage(locator: Locator) {
        save { positions.savePosition(bookUri, locator) }
        saveReadingTime()
    }

    private fun saveReadingTime(): Job {
        val time = timer.take()
        val isAtTheEnd = isAtTheEnd()
        return save {
            if (time > Duration.ZERO) statuses.addActiveReading(bookUri, time)
            // También aquí: los dos minutos pueden cumplirse ya en la última página.
            if (isAtTheEnd) statuses.finishReading(bookUri)
        }
    }

    /**
     * Se llegó a la última página leyendo, no por abrir el libro justo en ella. Tras un salto,
     * mientras se pueda volver, solo se está de paso: por ejemplo, para ver las ilustraciones.
     */
    private fun isAtTheEnd(): Boolean {
        val state = _uiState.value as? ReaderUiState.Reading ?: return false
        return hasTurnedPages && state.returnTo == null && state.voice == null &&
            endPage != null && endPage == state.locator
    }

    private fun updateReading(change: (ReaderUiState.Reading) -> ReaderUiState.Reading) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = change(state)
    }

    private fun setReturnTo(locator: Locator?) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = state.copy(returnTo = locator)
        save { positions.saveReturnPosition(bookUri, locator) }
    }

    /**
     * Guarda de una en una y en el orden en que se piden: el tiempo leído necesita que ya esté
     * la posición. NonCancellable: termina aunque se salga del lector enseguida.
     */
    private fun save(block: suspend () -> Unit): Job =
        viewModelScope.launch { withContext(NonCancellable) { saving.withLock { block() } } }

    /** Android la llama al salir del lector: se cierra el archivo. La voz sigue. */
    override fun onCleared() {
        voice.disconnect()
        (_uiState.value as? ReaderUiState.Reading)?.publication?.close()
    }

    /** Crea el ViewModel de un libro: Hilt pone el resto de las piezas. */
    @AssistedFactory
    interface Factory {
        fun create(bookUri: String): ReaderViewModel
    }
}
