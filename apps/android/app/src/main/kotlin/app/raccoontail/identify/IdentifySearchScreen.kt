package app.raccoontail.identify

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import app.raccoontail.importing.SearchOutcome
import app.raccoontail.importing.SearchProblem
import app.raccoontail.navigation.IdentifyRoute
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.CatalogCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.kindName

/**
 * Buscar en el catálogo (V14). Empieza con lo que la app encontró o buscando el título que
 * dedujo.
 *
 * @param onEditByHand es `null` si no se puede completar a mano: solo vale para archivos.
 */
@Composable
fun IdentifySearchScreen(
    target: IdentifyRoute,
    onClose: () -> Unit,
    onWorkClick: (entryId: Long) -> Unit,
    onEditByHand: (() -> Unit)?,
    viewModel: IdentifySearchViewModel =
        hiltViewModel<IdentifySearchViewModel, IdentifySearchViewModel.Factory> {
            it.create(target)
        }
) {
    val subject by viewModel.subject.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val isGone by viewModel.isGone.collectAsStateWithLifecycle()
    LaunchedEffect(isGone) { if (isGone) onClose() }

    IdentifySearchContent(
        subject = subject,
        results = results,
        onBack = onClose,
        onSearch = viewModel::search,
        onWorkClick = onWorkClick,
        onEditByHand = onEditByHand
    )
}

@Composable
private fun IdentifySearchContent(
    subject: IdentifySubject?,
    results: IdentifyResults,
    onBack: () -> Unit,
    onSearch: (text: String, kind: SeriesKind) -> Unit,
    onWorkClick: (entryId: Long) -> Unit,
    onEditByHand: (() -> Unit)?
) {
    Scaffold(
        topBar = {
            val isSeries = subject?.fileNames?.isEmpty() == true
            BackTopBar(
                stringResource(
                    if (isSeries) R.string.identify_series_title else R.string.identify_title
                ),
                onBack
            )
        }
    ) { innerPadding ->
        if (subject == null) return@Scaffold
        var text by rememberSaveable { mutableStateOf(subject.title) }
        var kind by rememberSaveable { mutableStateOf(subject.kind) }

        LazyColumn(
            Modifier
                .padding(innerPadding)
                // El teclado no tapa los resultados.
                .consumeWindowInsets(innerPadding)
                .imePadding()
                .fillMaxSize()
        ) {
            item {
                SearchFields(
                    subject = subject,
                    text = text,
                    kind = kind,
                    onTextChange = { text = it },
                    onKindChange = {
                        kind = it
                        onSearch(text, it)
                    },
                    onSearch = { onSearch(text, kind) }
                )
            }
            item { SearchStatus(results) }
            items(results.outcome?.works.orEmpty(), key = { it.id }) { saved ->
                WorkRow(saved, onClick = { onWorkClick(saved.id) })
                HorizontalDivider()
            }
            if (onEditByHand != null) item { NotListed(onEditByHand) }
        }
    }
}

@Composable
private fun SearchFields(
    subject: IdentifySubject,
    text: String,
    kind: SeriesKind,
    onTextChange: (String) -> Unit,
    onKindChange: (SeriesKind) -> Unit,
    onSearch: () -> Unit
) {
    val focus = LocalFocusManager.current
    Column(
        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Recuerda qué se está identificando, aunque se cambie lo que se busca.
        when (subject.fileNames.size) {
            0 -> Text(subject.title, style = MaterialTheme.typography.titleMedium)

            1 -> FileName(subject.fileNames.single())

            else ->
                Text(
                    pluralStringResource(
                        R.plurals.review_files,
                        subject.fileNames.size,
                        subject.fileNames.size
                    )
                )
        }
        OutlinedTextField(
            value = text,
            onValueChange = onTextChange,
            modifier = Modifier.fillMaxWidth(),
            label = { Text(stringResource(R.string.identify_search)) },
            leadingIcon = {
                Icon(painterResource(R.drawable.ic_search), contentDescription = null)
            },
            singleLine = true,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            keyboardActions =
                KeyboardActions(
                    onSearch = {
                        focus.clearFocus()
                        onSearch()
                    }
                )
        )
        FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
            for (option in SeriesKind.entries) {
                FilterChip(
                    selected = kind == option,
                    onClick = { onKindChange(option) },
                    label = { Text(kindName(option)) }
                )
            }
        }
    }
}

/** Qué pasa con la búsqueda: si sigue, si algo falló o si no hay nada. */
@Composable
private fun SearchStatus(results: IdentifyResults) {
    val outcome = results.outcome
    val problem =
        when (outcome?.problem) {
            SearchProblem.OFFLINE -> R.string.identify_offline
            SearchProblem.SOME_FAILED -> R.string.identify_some_failed
            SearchProblem.ALL_FAILED -> R.string.identify_all_failed
            null -> null
        }
    val isEmpty = outcome != null && outcome.works.isEmpty() && outcome.problem == null
    Column(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 8.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (results.isSearching) {
            Text(
                text = stringResource(R.string.identify_searching),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            LinearProgressIndicator(Modifier.fillMaxWidth())
        }
        if (problem != null) {
            Text(stringResource(problem), color = MaterialTheme.colorScheme.tertiary)
        }
        if (isEmpty) {
            Text(
                text = stringResource(R.string.identify_nothing),
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Una obra con dos nombres: así se reconoce por el que se sepa. */
@Composable
private fun WorkRow(saved: SavedWork, onClick: () -> Unit) {
    val work = saved.work
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.identify_choose),
                    onClick = onClick
                ).padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        CatalogCover(saved)
        Column(Modifier.weight(1f)) {
            Text(work.mainTitle, style = MaterialTheme.typography.titleMedium)
            work.secondTitle?.let { Text(it, style = MaterialTheme.typography.bodyMedium) }
            Text(
                text =
                    listOfNotNull(
                        kindName(work.kind),
                        // Muchos libros se llaman igual: el autor dice cuál es.
                        work.authors.firstOrNull().takeIf { work.kind == SeriesKind.OTHER },
                        work.year?.toString(),
                        catalogName(work.source)
                    ).joinToString(" · "),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun NotListed(onEditByHand: () -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
        horizontalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.identify_not_listed),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        TextButton(onClick = onEditByHand) { Text(stringResource(R.string.identify_by_hand)) }
    }
}

/** Los nombres propios no se traducen. */
internal fun catalogName(source: CatalogSource): String = when (source) {
    CatalogSource.ANILIST -> "AniList"
    CatalogSource.MANGAUPDATES -> "MangaUpdates"
    CatalogSource.OPEN_LIBRARY -> "Open Library"
}

internal fun previewWork(id: Long, romaji: String, english: String?) = SavedWork(
    id = id,
    work =
        CatalogWork(
            source = CatalogSource.ANILIST,
            externalId = "$id",
            kind = SeriesKind.LIGHT_NOVEL,
            titles =
                listOfNotNull(
                    CatalogTitle(romaji, TitleType.ROMAJI),
                    english?.let { CatalogTitle(it, TitleType.ENGLISH) }
                ),
            authors = listOf("Amamori Takibi"),
            year = 2021
        ),
    coverPath = null
)

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IdentifySearchPreview() {
    RaccoonTailTheme {
        IdentifySearchContent(
            subject = IdentifySubject("makeine", SeriesKind.LIGHT_NOVEL, listOf("m4k3ine001.epub")),
            results =
                IdentifyResults(
                    outcome =
                        SearchOutcome(
                            works =
                                listOf(
                                    previewWork(
                                        1,
                                        "Make Heroine ga Oosugiru!",
                                        "Too Many Losing Heroines!"
                                    ),
                                    previewWork(2, "Otra obra", null)
                                ),
                            problem = SearchProblem.OFFLINE
                        )
                ),
            onBack = {},
            onSearch = { _, _ -> },
            onWorkClick = {},
            onEditByHand = {}
        )
    }
}
