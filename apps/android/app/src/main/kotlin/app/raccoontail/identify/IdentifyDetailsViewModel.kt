package app.raccoontail.identify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.IdentifyRepository
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.review.ReviewRepository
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
    private val review: ReviewRepository,
    private val shelf: SeriesRepository,
    private val catalog: CatalogRepository,
    private val search: CatalogSearch,
    private val identify: IdentifyRepository
) : ViewModel() {
    private val _details = MutableStateFlow<IdentifyDetails?>(null)

    /** Es `null` mientras se traen los datos de la obra. */
    val details: StateFlow<IdentifyDetails?> = _details.asStateFlow()

    private val _isGone = MutableStateFlow(false)

    /** Ya no hay nada que identificar: se aprobó o se quitó con la app cerrada. */
    val isGone: StateFlow<Boolean> = _isGone.asStateFlow()

    private var isSaving = false

    init {
        viewModelScope.launch {
            val saved =
                withTimeoutOrNull(LONGEST_WAIT) { search.choose(entryId) } ?: catalog.byId(entryId)
            val found = saved?.let { findDetails(it) }
            if (found == null) _isGone.value = true else _details.value = found
        }
    }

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
        fun create(target: IdentifyRoute, entryId: Long): IdentifyDetailsViewModel
    }
}
