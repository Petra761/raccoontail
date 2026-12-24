package app.raccoontail.identify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.SeriesKind
import app.raccoontail.importing.CatalogSearch
import app.raccoontail.importing.SearchOutcome
import app.raccoontail.navigation.IdentifyRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/** Lo que se va a identificar. [fileNames] está vacía si es una serie entera del estante. */
data class IdentifySubject(val title: String, val kind: SeriesKind, val fileNames: List<String>)

/** @property outcome lo último que se encontró, o `null` si aún no se ha buscado. */
data class IdentifyResults(val isSearching: Boolean = false, val outcome: SearchOutcome? = null)

@HiltViewModel(assistedFactory = IdentifySearchViewModel.Factory::class)
class IdentifySearchViewModel @AssistedInject constructor(
    @Assisted private val target: IdentifyRoute,
    private val review: ReviewRepository,
    private val series: SeriesRepository,
    private val catalog: CatalogRepository,
    private val catalogSearch: CatalogSearch
) : ViewModel() {
    private val _subject = MutableStateFlow<IdentifySubject?>(null)

    /** Es `null` mientras se lee de la base de datos. */
    val subject: StateFlow<IdentifySubject?> = _subject.asStateFlow()

    private val _isGone = MutableStateFlow(false)

    /** Ya no hay nada que identificar: se aprobó o se quitó con la app cerrada. */
    val isGone: StateFlow<Boolean> = _isGone.asStateFlow()

    private val _results = MutableStateFlow(IdentifyResults())
    val results: StateFlow<IdentifyResults> = _results.asStateFlow()

    private var searchJob: Job? = null

    init {
        viewModelScope.launch {
            val found = findSubject()
            _subject.value = found
            if (found == null) {
                _isGone.value = true
                return@launch
            }
            // Si la app ya encontró opciones se ven de una vez, sin otra consulta.
            val seriesId = target.seriesId
            val options =
                when {
                    seriesId != null -> catalog.optionsForSeries(seriesId)

                    // Ya se aprobó con una de ellas, y era la equivocada.
                    target.volumeId != null -> emptyList()

                    else -> catalog.optionsForFiles(target.fileIds)
                }
            if (options.isEmpty()) {
                search(found.title, found.kind)
            } else {
                _results.value = IdentifyResults(outcome = SearchOutcome(options))
            }
        }
    }

    /** Busca [text]. Si había otra búsqueda en marcha, la cancela. */
    fun search(text: String, kind: SeriesKind) {
        if (text.isBlank()) return
        searchJob?.cancel()
        _results.value = IdentifyResults(isSearching = true)
        searchJob =
            viewModelScope.launch {
                val outcome = catalogSearch.search(text.trim(), kind)
                _results.value = IdentifyResults(outcome = outcome)
            }
    }

    private suspend fun findSubject(): IdentifySubject? {
        if (target.seriesId != null) {
            return series.shelf
                .first()
                .find { it.id == target.seriesId }
                ?.let { IdentifySubject(it.title, it.kind, fileNames = emptyList()) }
        }
        if (target.volumeId != null) {
            val shelf = series.shelf.first()
            for (one in shelf) {
                val volume = one.volumes.find { it.id == target.volumeId } ?: continue
                return IdentifySubject(one.title, one.kind, volume.files.map { it.fileName })
            }
            return null
        }
        val books = review.pending.first().filter { it.fileId in target.fileIds }
        val first = books.firstOrNull() ?: return null
        return IdentifySubject(first.title, first.kind, books.map { it.fileName })
    }

    @AssistedFactory
    interface Factory {
        fun create(target: IdentifyRoute): IdentifySearchViewModel
    }
}
