package app.raccoontail.identify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.IdentifyRepository
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.CoverColorsRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.importing.CatalogSearch
import app.raccoontail.navigation.IdentifyRoute
import dagger.assisted.Assisted
import dagger.assisted.AssistedFactory
import dagger.assisted.AssistedInject
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull

/** Con una conexión lenta no se espera más: se sigue con lo que ya se sabe de la obra. */
private val LONGEST_WAIT = 8.seconds

@HiltViewModel(assistedFactory = IdentifyDetailsViewModel.Factory::class)
class IdentifyDetailsViewModel @AssistedInject constructor(
    @Assisted private val target: IdentifyRoute,
    @Assisted private val entryId: Long,
    @Assisted known: IdentifySubject?,
    private val review: ReviewRepository,
    private val shelf: SeriesRepository,
    private val subjects: IdentifySubjects,
    private val catalog: CatalogRepository,
    private val search: CatalogSearch,
    private val identify: IdentifyRepository,
    private val coverColors: CoverColorsRepository
) : ViewModel() {
    private val _state = MutableStateFlow(IdentifyDetailsState(subject = known))
    val state: StateFlow<IdentifyDetailsState> = _state.asStateFlow()

    private val _isGone = MutableStateFlow(false)

    /** Ya no hay nada que identificar: se aprobó o se quitó con la app cerrada. */
    val isGone: StateFlow<Boolean> = _isGone.asStateFlow()

    private var isSaving = false

    init {
        viewModelScope.launch {
            showWhatIsKnown()
            val saved =
                withTimeoutOrNull(LONGEST_WAIT) { search.choose(entryId) } ?: catalog.byId(entryId)
            val found = saved?.let { findDetails(it) }
            if (found == null) _isGone.value = true else show(found)
        }
    }

    /** Los libros y la obra tal como están en el celular, mientras llega lo demás. */
    private suspend fun showWhatIsKnown() {
        val subject = subjects.find(target)
        _state.value = _state.value.copy(subject = subject, chosen = catalog.byId(entryId))
        _state.value = _state.value.withOwnColors()
    }

    private suspend fun show(details: IdentifyDetails) {
        // Los colores llegan a la vez que lo demás: si no, la pantalla cambiaría dos veces.
        _state.value =
            _state.value
                .copy(
                    details = details,
                    catalogColors = details.saved.coverPath?.let { coverColors.colorsOf(it) }
                ).withOwnColors()
    }

    private suspend fun IdentifyDetailsState.withOwnColors() =
        copy(ownColors = ownCovers.firstOrNull()?.path?.let { coverColors.colorsOf(it) })

    /** Es `null` si lo que se iba a identificar ya no está. */
    private suspend fun findDetails(saved: SavedWork): IdentifyDetails? {
        val allSeries = shelf.shelf.first()
        if (target.volumeId != null) {
            val series = allSeries.find { one -> one.volumes.any { it.id == target.volumeId } }
            val volume = series?.volumes?.find { it.id == target.volumeId } ?: return null
            return volumeDetails(saved, series, volume, allSeries)
        }
        if (target.seriesId != null) {
            val series = allSeries.find { it.id == target.seriesId } ?: return null
            return seriesDetails(saved, series, allSeries)
        }
        val books = review.pending.first().filter { it.fileId in target.fileIds }
        if (books.isEmpty()) return null
        val fileCover = books.singleOrNull()?.let { identify.fileCover(it.fileId) }
        return fileDetails(saved, books, allSeries, fileCover)
    }

    /** Guarda [form] en los archivos y avisa con [onSaved]. */
    fun saveFiles(form: IdentifyForm, onSaved: () -> Unit) {
        // Con dos toques seguidos se guarda una sola vez.
        if (isSaving) return
        isSaving = true
        viewModelScope.launch {
            identify.identifyFiles(entryId, form.title, form.volumeNumbers, form.cover)
            onSaved()
        }
    }

    @AssistedFactory
    interface Factory {
        /** @param known lo que ya se sabe de los libros, para no esperar a la base de datos. */
        fun create(
            target: IdentifyRoute,
            entryId: Long,
            known: IdentifySubject?
        ): IdentifyDetailsViewModel
    }
}
