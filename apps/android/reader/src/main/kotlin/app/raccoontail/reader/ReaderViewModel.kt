package app.raccoontail.reader

import android.content.Context
import androidx.core.net.toUri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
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

/** Lo que muestra la pantalla del lector en cada momento. */
internal sealed interface ReaderUiState {
    data object Loading : ReaderUiState

    data class Failed(val error: OpenBookError) : ReaderUiState

    data class Reading(
        val publication: Publication,
        val title: String,
        val toc: List<TocEntry>,
        /** Página que se está viendo. Es `null` si el libro se abre por primera vez. */
        val locator: Locator?
    ) : ReaderUiState {
        /** Avance en todo el libro, de 0 a 1. */
        val progress: Float get() = locator?.locations?.totalProgression?.toFloat() ?: 0f

        /** Capítulo actual, como posición dentro de [toc]. */
        val currentTocIndex: Int?
            get() =
                currentEntryIndex(
                    entries = toc,
                    readingOrderIndex =
                        locator?.let { publication.readingOrder.indexOfFirstWithHref(it.href) }
                )
    }
}

/**
 * Abre el libro, recuerda por dónde va y guarda la posición en cada cambio de página.
 * Sobrevive a girar el celular, así que el libro no se vuelve a abrir.
 */
internal class ReaderViewModel(
    private val bookUri: String,
    private val bookOpener: BookOpener,
    private val positions: ReadingPositionRepository
) : ViewModel() {
    private val _uiState = MutableStateFlow<ReaderUiState>(ReaderUiState.Loading)
    val uiState: StateFlow<ReaderUiState> = _uiState.asStateFlow()

    init {
        viewModelScope.launch { openBook() }
    }

    private suspend fun openBook() {
        // La posición se lee antes de mostrar nada: el libro aparece ya en su página.
        val savedLocator = positions.position(bookUri)?.toLocator()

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
                        locator = savedLocator
                    )
                positions.saveLastBook(LastBook(uri = bookUri, title = title))
            }
        }
    }

    /** El lector avisa aquí cada vez que cambia la página. */
    fun onPageChanged(locator: Locator) {
        val state = _uiState.value as? ReaderUiState.Reading ?: return
        _uiState.value = state.copy(locator = locator)
        viewModelScope.launch {
            // NonCancellable: termina de guardar aunque se salga del lector justo
            // después de pasar la página.
            withContext(NonCancellable) {
                positions.savePosition(bookUri, locator.toJSON().toString())
            }
        }
    }

    /** Android la llama al salir del lector: se cierra el archivo. */
    override fun onCleared() {
        (_uiState.value as? ReaderUiState.Reading)?.publication?.close()
    }

    companion object {
        /** Indica a Android cómo crear este ViewModel, que necesita saber qué libro abrir. */
        fun factory(context: Context, bookUri: String): ViewModelProvider.Factory {
            val appContext = context.applicationContext
            return viewModelFactory {
                initializer {
                    ReaderViewModel(
                        bookUri = bookUri,
                        bookOpener = BookOpener(appContext),
                        positions = ReadingPositionRepository.create(appContext)
                    )
                }
            }
        }
    }
}

/** Si el texto guardado no se entiende, el libro se abre desde el principio. */
private fun String.toLocator(): Locator? =
    runCatching { Locator.fromJSON(JSONObject(this)) }.getOrNull()
