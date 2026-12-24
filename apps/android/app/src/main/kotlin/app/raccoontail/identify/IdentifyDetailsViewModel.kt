package app.raccoontail.identify

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.IdentifyRepository
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.findWork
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

/**
 * La obra elegida y lo que se identifica con ella.
 *
 * @property series la serie que se identifica, o `null` si son archivos.
 * @property fileCover la portada que trae el archivo, si es uno solo.
 */
data class IdentifyDetails(
    val saved: SavedWork,
    val books: List<PendingBook>,
    val series: ShelfSeries?,
    val shelf: List<ShelfSeries>,
    val fileCover: String?
) {
    val currentTitle: String get() = series?.title ?: books.first().title

    /** Ya era esta obra: solo se cambia el nombre, el tomo o la portada. */
    val isSameWork: Boolean
        get() = (series?.catalogEntryId ?: books.firstOrNull()?.catalogEntryId) == saved.id

    /** La otra serie del estante que ya es esta obra. Al guardar se unen. */
    val seriesToJoin: ShelfSeries?
        get() = series?.let { shelf.minus(it).findWork(saved.id, saved.work) }
}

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
            val books = review.pending.first().filter { it.fileId in target.fileIds }
            val allSeries = shelf.shelf.first()
            val series = allSeries.find { it.id == target.seriesId }
            if (saved == null || (books.isEmpty() && series == null)) {
                _isGone.value = true
                return@launch
            }
            val fileCover = books.singleOrNull()?.let { identify.fileCover(it.fileId) }
            _details.value = IdentifyDetails(saved, books, series, allSeries, fileCover)
        }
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
