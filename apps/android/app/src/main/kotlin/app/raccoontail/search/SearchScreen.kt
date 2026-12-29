package app.raccoontail.search

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.LibrarySearch
import app.raccoontail.domain.SearchResults
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.previewShelf
import app.raccoontail.ui.components.CenteredMessage
import app.raccoontail.ui.components.NoticeCard
import app.raccoontail.ui.components.NoticeHost

/** Lo que se puede hacer en la búsqueda, además de abrir un resultado. */
class SearchEvents(
    /** Se usó la búsqueda: pasa a las recientes. */
    val onRemember: () -> Unit,
    val onForget: (String) -> Unit,
    val onReview: () -> Unit,
    val onBack: () -> Unit
)

/** Búsqueda (V06): encuentra series y tomos de la biblioteca por cualquiera de sus nombres. */
@Composable
fun SearchScreen(
    actions: ShelfActions,
    onReviewClick: () -> Unit,
    onBack: () -> Unit,
    snackbar: SnackbarHostState,
    viewModel: SearchViewModel = hiltViewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    // Se conserva también cuando Android cierra la app en segundo plano.
    val field = rememberTextFieldState()
    LaunchedEffect(field) {
        snapshotFlow { field.text.toString() }.collect(viewModel::search)
    }

    SearchContent(
        state = state,
        field = field,
        events =
            SearchEvents(
                onRemember = { viewModel.remember(field.text.toString()) },
                onForget = viewModel::forget,
                onReview = onReviewClick,
                onBack = onBack
            ),
        actions = actions,
        snackbar = snackbar
    )
}

@Composable
internal fun SearchContent(
    state: SearchUiState?,
    field: TextFieldState,
    events: SearchEvents,
    actions: ShelfActions,
    snackbar: SnackbarHostState
) {
    Scaffold(
        // El teclado no tapa ni los resultados ni el aviso con "Deshacer".
        modifier = Modifier.imePadding(),
        topBar = { SearchField(field, events) },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(Modifier.padding(innerPadding).fillMaxSize()) {
            when {
                state == null -> Unit

                field.text.isBlank() ->
                    recentSearches(
                        recent = state.recent,
                        // Con el cursor al final, para seguir escribiendo.
                        onClick = { field.setTextAndPlaceCursorAtEnd(it) },
                        onForget = events.onForget
                    )

                // Aún no hay resultados de lo que se acaba de escribir en el campo vacío.
                state.query.isBlank() -> Unit

                state.results.isEmpty -> item(key = "nothing") { NothingFound(state.query) }

                else -> results(state.results, events, actions)
            }
        }
    }
}

@Composable
private fun SearchField(field: TextFieldState, events: SearchEvents) {
    val focusManager = LocalFocusManager.current
    val focus = remember { FocusRequester() }
    // Solo al entrar: al volver de un resultado, el teclado taparía la lista.
    var hasAskedFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hasAskedFocus) focus.requestFocus()
        hasAskedFocus = true
    }
    OutlinedTextField(
        state = field,
        modifier =
            Modifier
                .statusBarsPadding()
                .fillMaxWidth()
                .padding(horizontal = ScreenMargin, vertical = 8.dp)
                .focusRequester(focus),
        placeholder = { Text(stringResource(R.string.search_hint)) },
        leadingIcon = {
            IconButton(onClick = events.onBack) {
                Icon(
                    painter = painterResource(app.raccoontail.design.R.drawable.design_ic_back),
                    contentDescription = stringResource(R.string.action_back)
                )
            }
        },
        trailingIcon = {
            if (field.text.isNotEmpty()) {
                IconButton(
                    onClick = {
                        field.clearText()
                        focus.requestFocus()
                    }
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_close),
                        contentDescription = stringResource(R.string.search_clear)
                    )
                }
            }
        },
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        onKeyboardAction = {
            focusManager.clearFocus()
            events.onRemember()
        },
        lineLimits = TextFieldLineLimits.SingleLine,
        shape = CircleShape
    )
}

private fun LazyListScope.recentSearches(
    recent: List<String>,
    onClick: (String) -> Unit,
    onForget: (String) -> Unit
) {
    if (recent.isEmpty()) return
    item(key = "recent") { SectionTitle(stringResource(R.string.search_recent)) }
    items(recent, key = { "recent $it" }) { search ->
        RecentSearch(
            text = search,
            onClick = { onClick(search) },
            onForget = { onForget(search) }
        )
    }
}

@Composable
private fun RecentSearch(text: String, onClick: () -> Unit, onForget: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(start = ScreenMargin),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_history),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = text,
            modifier = Modifier.weight(1f).padding(horizontal = 16.dp),
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        IconButton(onClick = onForget) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.search_forget, text),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

private fun LazyListScope.results(
    results: SearchResults,
    events: SearchEvents,
    actions: ShelfActions
) {
    if (results.series.isNotEmpty()) {
        item(key = "series") { SectionTitle(stringResource(R.string.search_series)) }
        items(results.series, key = { "series ${it.series.id}" }) { result ->
            SeriesResultRow(
                result = result,
                onClick = {
                    events.onRemember()
                    actions.onSeries(result.series.id)
                }
            )
        }
    }
    if (results.volumes.isNotEmpty()) {
        val hasBooks = results.volumes.any { it.series.isStandalone }
        item(key = "volumes") {
            SectionTitle(
                stringResource(if (hasBooks) R.string.search_books else R.string.series_volumes)
            )
        }
        items(results.volumes, key = { "volume ${it.volume.id}" }) { result ->
            VolumeResultRow(
                result = result,
                onClick = {
                    events.onRemember()
                    actions.onOpen(result.series, result.volume)
                },
                onMenu = { actions.onMenu(result.series, result.volume) }
            )
        }
    }
    if (results.pendingCount > 0) {
        item(key = "pending") {
            NoticeCard(
                text =
                    pluralStringResource(
                        R.plurals.search_pending,
                        results.pendingCount,
                        results.pendingCount
                    ),
                containerColor = MaterialTheme.colorScheme.tertiaryContainer,
                contentColor = MaterialTheme.colorScheme.onTertiaryContainer,
                onClick = {
                    events.onRemember()
                    events.onReview()
                }
            )
        }
    }
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(horizontal = ScreenMargin)
                .padding(top = 16.dp, bottom = 4.dp)
                .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun NothingFound(query: String) {
    // TalkBack lo lee al aparecer: el foco sigue en el campo.
    Box(Modifier.semantics { liveRegion = LiveRegionMode.Polite }) {
        CenteredMessage(
            title = stringResource(R.string.search_nothing_title, query.trim()),
            message = stringResource(R.string.search_nothing),
            image = {
                Icon(
                    painter = painterResource(R.drawable.ic_search),
                    contentDescription = null,
                    modifier = Modifier.size(48.dp),
                    tint = MaterialTheme.colorScheme.primary
                )
            }
        )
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
