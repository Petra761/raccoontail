package app.raccoontail.search

import android.content.res.Configuration
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.NoticeKind
import app.raccoontail.design.NoticeObi
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.domain.LibrarySearch
import app.raccoontail.domain.SearchResults
import app.raccoontail.flight.part
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.previewShelf
import app.raccoontail.ui.components.NoticeHost

/** Lo que se puede hacer en la búsqueda, además de abrir un resultado. */
class SearchEvents(
    /** Se usó la búsqueda: pasa a las recientes. */
    val onRemember: () -> Unit,
    val onForget: (String) -> Unit,
    val onReview: () -> Unit,
    val onBack: () -> Unit
)

/**
 * Búsqueda (V06): encuentra series y tomos de la biblioteca por cualquiera de sus nombres.
 *
 * @param unfolded cuánto se ha desplegado al entrar, de 0 a 1. Ver [searchUnfolding].
 */
@Composable
fun SearchScreen(
    actions: ShelfActions,
    onReviewClick: () -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    unfolded: () -> Float = { 1f },
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Se conserva también cuando Android cierra la app en segundo plano.
    val field = rememberTextFieldState()
    val focusManager = LocalFocusManager.current
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect(viewModel::search)
    }

    SearchContent(
        state = state,
        field = field,
        events =
            SearchEvents(
                onRemember = {
                    // Lo que se abre no debe aparecer detrás del teclado.
                    focusManager.clearFocus()
                    viewModel.remember(field.text.toString())
                },
                onForget = viewModel::forget,
                onReview = onReviewClick,
                onBack = onBack
            ),
        actions = actions,
        snackbar = snackbar,
        unfolded = unfolded
    )
}

@Composable
internal fun SearchContent(
    state: SearchUiState?,
    field: TextFieldState,
    events: SearchEvents,
    actions: ShelfActions,
    snackbar: SnackbarHostState,
    unfolded: () -> Float = { 1f }
) {
    val background = LocalBookColors.current.background
    val recentColors = remember { RecentColors() }
    Scaffold(
        // El teclado no tapa ni los resultados ni el aviso con "Deshacer".
        modifier =
            Modifier
                .drawBehind { drawRect(background, alpha = part(unfolded(), 0.1f, 0.6f)) }
                .imePadding(),
        containerColor = Color.Transparent,
        contentColor = LocalBookColors.current.onBackground,
        topBar = { SearchField(field, events, unfolded) },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.padding(innerPadding).fillMaxSize().arrivesAfterField(unfolded),
            contentPadding = PaddingValues(top = 14.dp, bottom = 24.dp)
        ) {
            when {
                state == null -> Unit

                field.text.isBlank() ->
                    recentSearches(
                        recent = state.recent,
                        colors = recentColors,
                        // Con el cursor al final, para seguir escribiendo.
                        onClick = { field.setTextAndPlaceCursorAtEnd(it) },
                        onForget = events.onForget
                    )

                // Aún no hay resultados de lo que se acaba de escribir en el campo vacío.
                state.query.isBlank() -> Unit

                state.results.isEmpty ->
                    item(key = "nothing") { NothingFound(state.query.trim()) }

                else -> results(state.results, events, actions)
            }
        }
    }
}

/** Lo de debajo del campo sube un poco mientras aparece. */
private fun Modifier.arrivesAfterField(unfolded: () -> Float) = graphicsLayer {
    val shown = EaseOutCubic.transform(part(unfolded(), 0.35f, 1f))
    alpha = shown
    translationY = 18.dp.toPx() * (1 - shown)
}

private fun LazyListScope.recentSearches(
    recent: List<String>,
    colors: RecentColors,
    onClick: (String) -> Unit,
    onForget: (String) -> Unit
) {
    if (recent.isEmpty()) return
    item(key = "recent") {
        Text(
            text = stringResource(R.string.search_recent),
            modifier =
                Modifier
                    .padding(horizontal = ScreenMargin)
                    .padding(top = 2.dp, bottom = 10.dp)
                    .semantics { heading() },
            style = SectionStyle
        )
    }
    items(recent, key = { "recent $it" }) { search ->
        RecentSearch(
            text = search,
            color = colors[search],
            onClick = { onClick(search) },
            onForget = { onForget(search) },
            modifier = Modifier.animateItem()
        )
    }
    item(key = "board") {
        ShelfBoard(Modifier.animateItem().padding(horizontal = ScreenMargin))
    }
}

private fun LazyListScope.results(
    results: SearchResults,
    events: SearchEvents,
    actions: ShelfActions
) {
    // Abrir un resultado es haber usado la búsqueda.
    val rememberingActions =
        ShelfActions(
            onOpen = { series, volume ->
                events.onRemember()
                actions.onOpen(series, volume)
            },
            onMenu = actions.onMenu,
            onSeries = { id ->
                events.onRemember()
                actions.onSeries(id)
            }
        )
    items(results.showcases(), key = { it.key }) { showcase ->
        ResultShowcase(showcase, rememberingActions, Modifier.animateItem())
    }
    if (results.pendingCount > 0) {
        item(key = "pending") {
            NoticeObi(
                kind = NoticeKind.NEW_BOOKS,
                text =
                    pluralStringResource(
                        R.plurals.search_pending,
                        results.pendingCount,
                        results.pendingCount
                    ),
                onClick = {
                    events.onRemember()
                    events.onReview()
                },
                modifier = Modifier.animateItem()
            )
        }
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun SearchPreview() {
    val shelf = previewShelf().map { it.copy(otherTitles = listOf("Example Series")) }
    RaccoonTailTheme {
        SearchContent(
            state =
                SearchUiState(
                    query = "example",
                    results = LibrarySearch(
                        shelf,
                        emptyList()
                    ).find("example").copy(pendingCount = 2),
                    recent = emptyList()
                ),
            field = rememberTextFieldState("example"),
            events = SearchEvents({}, {}, {}, {}),
            actions = ShelfActions({ _, _ -> }, { _, _ -> }, {}),
            snackbar = remember { SnackbarHostState() }
        )
    }
}
