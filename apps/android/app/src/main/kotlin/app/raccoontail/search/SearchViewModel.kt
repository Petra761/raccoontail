package app.raccoontail.search

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.RecentSearchesRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.LibrarySearch
import app.raccoontail.domain.SearchResults
import dagger.hilt.android.lifecycle.HiltViewModel
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flowOn
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

/**
 * @property query lo que se buscó para obtener [results]. Va un instante por detrás de lo que
 *   se escribe.
 */
data class SearchUiState(val query: String, val results: SearchResults, val recent: List<String>)

@HiltViewModel
class SearchViewModel @Inject constructor(
    series: SeriesRepository,
    review: ReviewRepository,
    private val recentSearches: RecentSearchesRepository
) : ViewModel() {
    private val query = MutableStateFlow("")

    // Se prepara otra vez solo si cambia la biblioteca, no con cada letra.
    private val library = combine(series.shelf, review.pending, ::LibrarySearch)

    /** Es `null` mientras se lee de la base de datos. */
    val uiState: StateFlow<SearchUiState?> =
        combine(query, library, recentSearches.searches) { query, library, recent ->
            SearchUiState(query, library.find(query), recent)
        }.flowOn(Dispatchers.Default)
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5_000), null)

    fun search(text: String) {
        query.value = text
    }

    /** Guarda [search] entre las recientes. */
    fun remember(search: String) {
        viewModelScope.launch { recentSearches.add(search) }
    }

    fun forget(search: String) {
        viewModelScope.launch { recentSearches.remove(search) }
    }
}
