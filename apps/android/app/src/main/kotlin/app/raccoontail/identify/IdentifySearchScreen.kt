package app.raccoontail.identify

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LinkButton
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperField
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.importing.SearchOutcome
import app.raccoontail.importing.SearchProblem
import app.raccoontail.navigation.IdentifyRoute
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.search.EmptySpotOnShelf
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.kindName

/** Con más, no se distinguirían. */
private const val MOST_IN_STACK = 8

/** Con la letra grande hay que dejar sitio al texto de al lado. */
private const val MOST_WITH_LARGE_TEXT = 4

/** Cuántos escaparates vacíos se ven mientras se busca. */
private const val LOADING_WINDOWS = 2

/**
 * Buscar en el catálogo (V14). Empieza con lo que la app encontró o buscando el título que
 * dedujo.
 *
 * @param known lo que ya se sabe de los libros, para que lleguen a la vez que la pantalla.
 * @param onWorkClick recibe también los libros que se ven, que pasan a la pantalla siguiente.
 * @param onEditByHand es `null` si no se puede completar a mano: solo vale para archivos.
 */
@Composable
fun IdentifySearchScreen(
    target: IdentifyRoute,
    known: IdentifySubject?,
    entrance: BooksEntrance,
    onClose: () -> Unit,
    onWorkClick: (entryId: Long, books: List<Long>) -> Unit,
    onEditByHand: (() -> Unit)?,
    viewModel: IdentifySearchViewModel =
        hiltViewModel<IdentifySearchViewModel, IdentifySearchViewModel.Factory> {
            it.create(target, known)
        }
) {
    val subject by viewModel.subject.collectAsStateWithLifecycle()
    val results by viewModel.results.collectAsStateWithLifecycle()
    val isGone by viewModel.isGone.collectAsStateWithLifecycle()
    LaunchedEffect(isGone) { if (isGone) onClose() }
    BackHandler(enabled = hasBackButton(), onBack = onClose)

    BookTheme(palette = null) {
        BooksEntranceBox(entrance, LocalBookColors.current.background) {
            IdentifySearchContent(
                subject = subject,
                results = results,
                onBack = onClose,
                onSearch = viewModel::search,
                onWorkClick = { entryId ->
                    onWorkClick(entryId, subject?.covers.orEmpty().map { it.id })
                },
                onEditByHand = onEditByHand
            )
        }
    }
}

@Composable
internal fun IdentifySearchContent(
    subject: IdentifySubject?,
    results: IdentifyResults,
    onBack: () -> Unit,
    onSearch: (text: String, kind: SeriesKind) -> Unit,
    onWorkClick: (entryId: Long) -> Unit,
    onEditByHand: (() -> Unit)?
) {
    val listState = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { listState.canScrollBackward } }
    Scaffold(
        // El fondo lo pone quien trae los libros volando.
        containerColor = Color.Transparent,
        contentColor = LocalBookColors.current.onBackground,
        topBar = {
            val isSeries = subject?.fileNames?.isEmpty() == true
            Box(Modifier.appearsWithBooks()) {
                BackTopBar(
                    title = searchTitle(isSeries),
                    onBack = onBack,
                    isScrolled = isScrolled
                )
            }
        }
    ) { innerPadding ->
        if (subject == null) return@Scaffold
        var text by rememberSaveable { mutableStateOf(subject.title) }
        var kind by rememberSaveable { mutableStateOf(subject.kind) }

        LazyColumn(
            modifier =
                Modifier
                    .padding(top = innerPadding.calculateTopPadding())
                    // El teclado no tapa los resultados.
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .fillMaxSize(),
            state = listState,
            contentPadding = PaddingValues(bottom = innerPadding.calculateBottomPadding() + 16.dp)
        ) {
            item(key = "libros") { SubjectShelf(subject) }
            item(key = "campo") {
                TitleField(
                    text = text,
                    onChange = { text = it },
                    onSearch = { onSearch(text, kind) },
                    modifier =
                        Modifier
                            .appearsAfterBooks()
                            .padding(start = ScreenMargin, top = 16.dp, end = ScreenMargin)
                )
            }
            item(key = "tipos") {
                Box(Modifier.appearsAfterBooks().padding(top = 18.dp, bottom = 14.dp)) {
                    KindTabs(kind) {
                        kind = it
                        onSearch(text, it)
                    }
                }
            }
            item(key = "estado") { SearchStatus(results, text, Modifier.appearsAfterBooks()) }
            items(results.outcome?.works.orEmpty(), key = { it.id }) { saved ->
                WorkShowcase(
                    saved = saved,
                    onClick = { onWorkClick(saved.id) },
                    modifier = Modifier.appearsAfterBooks()
                )
            }
            if (onEditByHand != null) {
                item(key = "a mano") { NotListed(onEditByHand, Modifier.appearsAfterBooks()) }
            }
        }
    }
}

@Composable
private fun searchTitle(isSeries: Boolean): String =
    stringResource(if (isSeries) R.string.identify_series_title else R.string.identify_title)

/** Recuerda qué se está identificando, aunque se cambie lo que se busca. */
@Composable
private fun SubjectShelf(subject: IdentifySubject) {
    val isLarge = LocalDensity.current.fontScale > LARGE_TEXT
    Column {
        Row(
            modifier = Modifier.heightIn(min = 136.dp).padding(horizontal = 18.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            BookStack(
                covers = subject.covers.take(if (isLarge) MOST_WITH_LARGE_TEXT else MOST_IN_STACK),
                title = subject.title,
                coverWidth = 86.dp,
                step = 18.dp
            )
            val beside = Modifier.appearsAfterBooks().padding(bottom = 12.dp)
            val count = subject.fileNames.size
            when (count) {
                0 -> SubjectName(subject.title, beside)

                1 -> FileName(subject.fileNames.single(), beside)

                else ->
                    SubjectName(pluralStringResource(R.plurals.review_files, count, count), beside)
            }
        }
        ShelfBoard(Modifier.appearsAfterBooks(), isThick = true)
    }
}

@Composable
private fun SubjectName(text: String, modifier: Modifier) =
    Text(text, modifier, style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp))

@Composable
private fun TitleField(
    text: String,
    onChange: (String) -> Unit,
    onSearch: () -> Unit,
    modifier: Modifier
) {
    val focus = LocalFocusManager.current
    PaperField(
        value = text,
        onValueChange = onChange,
        label = stringResource(R.string.identify_search),
        modifier = modifier,
        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
        keyboardActions =
            KeyboardActions(
                onSearch = {
                    focus.clearFocus()
                    onSearch()
                }
            ),
        leading = {
            Icon(
                painter = painterResource(R.drawable.ic_search),
                contentDescription = null,
                tint = LocalBookColors.current.onPaper
            )
        }
    )
}

/** Qué pasa con la búsqueda: si sigue, si algo falló o si no hay nada. */
@Composable
private fun SearchStatus(results: IdentifyResults, query: String, modifier: Modifier) {
    val outcome = results.outcome
    val problem =
        when (outcome?.problem) {
            SearchProblem.OFFLINE -> R.string.identify_offline
            SearchProblem.SOME_FAILED -> R.string.identify_some_failed
            SearchProblem.ALL_FAILED -> R.string.identify_all_failed
            null -> null
        }
    val isEmpty = outcome != null && outcome.works.isEmpty() && outcome.problem == null
    // TalkBack lo lee al aparecer: el foco sigue en el campo.
    Column(modifier.fillMaxWidth().semantics { liveRegion = LiveRegionMode.Polite }) {
        if (results.isSearching) {
            Text(
                text = stringResource(R.string.identify_searching),
                modifier = Modifier.padding(
                    start = ScreenMargin,
                    end = ScreenMargin,
                    bottom = 12.dp
                ),
                style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp)
            )
            repeat(LOADING_WINDOWS) { LoadingShowcase() }
        }
        if (problem != null) {
            IdentifyNotice(
                text = stringResource(problem),
                modifier = Modifier.padding(top = 4.dp, bottom = 14.dp)
            ) { NoSignalPicture() }
        }
        if (isEmpty) NothingInCatalog(query)
    }
}

/** El hueco del libro que se buscaba, y qué se puede probar. */
@Composable
private fun NothingInCatalog(query: String) {
    // Lo que se buscó, aunque después se escriba otra cosa.
    val searched = remember { query }
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EmptySpotOnShelf(searched, DpSize(92.dp, 128.dp))
        Text(
            text = stringResource(R.string.identify_nothing),
            modifier = Modifier.padding(horizontal = 24.dp, vertical = 14.dp),
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun NotListed(onEditByHand: () -> Unit, modifier: Modifier) {
    FlowRow(
        modifier = modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
        horizontalArrangement = Arrangement.Center,
        itemVerticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = stringResource(R.string.identify_not_listed),
            color = LocalBookColors.current.onBackgroundSoft,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp)
        )
        LinkButton(stringResource(R.string.identify_by_hand), onEditByHand)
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
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun IdentifySearchPreview() {
    RaccoonTailTheme {
        Surface(color = LocalBookColors.current.background) {
            IdentifySearchContent(
                subject =
                    IdentifySubject(
                        title = "makeine",
                        kind = SeriesKind.LIGHT_NOVEL,
                        fileNames = listOf("m4k3ine001.epub"),
                        covers = listOf(SubjectCover(1, path = null))
                    ),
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
}
