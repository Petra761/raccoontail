package app.raccoontail.identify

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LinkButton
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.formatVolume
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.navigation.IdentifyRoute
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.SaveBar
import app.raccoontail.ui.components.VolumeHelp
import app.raccoontail.ui.components.formArea
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.kindName

/** Cuántos nombres se ven sin pedir más. Un catálogo puede dar veinte. */
private const val VISIBLE_TITLES = 3

/** Conserva lo elegido al girar el celular. */
private val IdentifyFormSaver =
    listSaver<IdentifyForm, Any>(
        save = { form ->
            listOf(
                ArrayList(form.titles),
                form.title,
                form.cover.name,
                form.volumes.keys.toLongArray(),
                ArrayList(form.volumes.values)
            )
        },
        restore = { (titles, title, cover, fileIds, volumes) ->
            IdentifyForm(
                titles = (titles as List<*>).map { it as String },
                title = title as String,
                volumes =
                    (fileIds as LongArray).zip((volumes as List<*>).map { it as String }).toMap(),
                cover = CoverChoice.valueOf(cover as String)
            )
        }
    )

/**
 * Nombre, tomo y portada (V15): lo que falta decidir después de elegir la obra. Con una serie
 * entera solo se elige el nombre.
 *
 * @param known ver [IdentifySearchScreen].
 */
@Composable
fun IdentifyDetailsScreen(
    target: IdentifyRoute,
    entryId: Long,
    known: IdentifySubject?,
    entrance: BooksEntrance,
    onBack: () -> Unit,
    onFilesSaved: () -> Unit,
    onSaveSeries: (seriesId: Long, title: String) -> Unit,
    onSaveVolume: (volumeId: Long, title: String, number: Double?) -> Unit,
    viewModel: IdentifyDetailsViewModel =
        hiltViewModel<IdentifyDetailsViewModel, IdentifyDetailsViewModel.Factory> {
            it.create(target, entryId, known)
        }
) {
    val state by viewModel.state.collectAsStateWithLifecycle()
    val isGone by viewModel.isGone.collectAsStateWithLifecycle()
    LaunchedEffect(isGone) { if (isGone) onBack() }
    BackHandler(enabled = hasBackButton(), onBack = onBack)

    IdentifyDetailsContent(
        state = state,
        entryId = entryId,
        onBack = onBack,
        onSave = { form ->
            val (_, seriesId, volumeId) = target
            when {
                seriesId != null -> onSaveSeries(seriesId, form.title)

                volumeId != null ->
                    onSaveVolume(volumeId, form.title, form.volumeNumbers.values.single())

                else -> viewModel.saveFiles(form, onFilesSaved)
            }
        },
        frame = { content ->
            BooksEntranceBox(entrance, LocalBookColors.current.background, content)
        }
    )
}

/** @param frame lo que envuelve la pantalla, ya con los colores de la obra. */
@Composable
internal fun IdentifyDetailsContent(
    state: IdentifyDetailsState,
    entryId: Long,
    onBack: () -> Unit,
    onSave: (IdentifyForm) -> Unit,
    frame: @Composable (content: @Composable () -> Unit) -> Unit = { it() }
) {
    val details = state.details
    val form = details?.let { rememberForm(it) }
    val colors = state.colors(form?.value?.cover)
    // Al guardar, el libro que vuelve a su caja es el que lleva la portada elegida.
    var isSaved by rememberSaveable { mutableStateOf(false) }

    BookTheme(rememberBookPalette(colors?.spine, colors?.accent)) {
        frame {
            val scroll = rememberScrollState()
            val isScrolled by remember { derivedStateOf { scroll.canScrollBackward } }
            Scaffold(
                // El fondo lo pone quien trae los libros volando.
                containerColor = Color.Transparent,
                contentColor = LocalBookColors.current.onBackground,
                topBar = {
                    Box(Modifier.appearsWithBooks()) {
                        BackTopBar(
                            title = details?.saved?.work?.mainTitle.orEmpty(),
                            onBack = onBack,
                            isScrolled = isScrolled,
                            titleStyle = WorkTitleStyle
                        )
                    }
                },
                bottomBar = {
                    if (form != null) {
                        SaveBar(enabled = form.value.canSave) {
                            isSaved = true
                            onSave(form.value)
                        }
                    }
                }
            ) { innerPadding ->
                Column(Modifier.fillMaxSize().formArea(innerPadding).verticalScroll(scroll)) {
                    CoverStage(
                        state = state,
                        entryId = entryId,
                        cover = form?.value?.cover,
                        onCover = { form?.run { value = value.copy(cover = it) } },
                        isSaved = isSaved
                    )
                    if (details == null || form == null) {
                        LoadingWork()
                    } else {
                        DetailsForm(state, details, form.value) { form.value = it }
                    }
                }
            }
        }
    }
}

@Composable
private fun rememberForm(details: IdentifyDetails): MutableState<IdentifyForm> {
    val locale = currentLocale()
    return rememberSaveable(stateSaver = IdentifyFormSaver) {
        mutableStateOf(
            identifyForm(
                work = details.saved.work,
                currentTitle = details.currentTitle,
                books = details.books,
                locale = locale,
                hasFileCover = details.fileCover != null,
                keepTitle = details.keepTitle
            )
        )
    }
}

@Composable
private fun LoadingWork() {
    Text(
        text = stringResource(R.string.identify_loading),
        modifier =
            Modifier
                .appearsAfterBooks()
                .padding(horizontal = ScreenMargin, vertical = 14.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp)
    )
}

@Composable
private fun DetailsForm(
    state: IdentifyDetailsState,
    details: IdentifyDetails,
    form: IdentifyForm,
    onChange: (IdentifyForm) -> Unit
) {
    Column(Modifier.appearsAfterBooks().padding(bottom = 24.dp)) {
        WorkSummary(details.saved.work)
        Notices(details, form)
        TitleChoice(form, onChange)
        if (details.books.isNotEmpty()) {
            SectionTitle(stringResource(R.string.edit_volume))
            VolumeFields(details.books, state.subject?.covers.orEmpty(), form, onChange)
            VolumeHelp(
                volumes = form.volumes.values,
                modifier = Modifier.padding(start = ScreenMargin, top = 8.dp, end = ScreenMargin)
            )
        }
    }
}

/** Qué obra es y de dónde salen sus datos. Los catálogos piden el enlace. */
@Composable
private fun WorkSummary(work: CatalogWork) {
    val uriHandler = LocalUriHandler.current
    Column(Modifier.padding(start = ScreenMargin, top = 14.dp, end = ScreenMargin)) {
        Text(
            text =
                (listOf(kindName(work.kind)) + work.authors + listOfNotNull(work.year?.toString()))
                    .joinToString(" · "),
            color = LocalBookColors.current.onBackgroundSoft,
            style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp, lineHeight = 22.sp)
        )
        val credit = stringResource(R.string.identify_credit, catalogName(work.source))
        val url = work.pageUrl
        if (url == null) {
            Text(
                text = credit,
                modifier = Modifier.padding(vertical = 8.dp),
                style = MaterialTheme.typography.bodyMedium
            )
        } else {
            TextLink(credit) {
                try {
                    uriHandler.openUri(url)
                } catch (_: IllegalArgumentException) {
                    // Sin navegador instalado no hay nada que abrir.
                }
            }
        }
    }
}

/** Avisa antes de guardar si la serie o el tomo ya están en el estante. */
@Composable
private fun Notices(details: IdentifyDetails, form: IdentifyForm) {
    val isVolume = details.volume != null
    Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
        details.seriesToJoin?.let {
            val text = if (isVolume) R.string.identify_volume_joins else R.string.identify_joins
            IdentifyNotice(stringResource(text, it.title)) { JoiningPicture() }
        }
        val owned = details.ownedVolumes(form.title, form.volumeNumbers.values)
        if (owned.isNotEmpty()) {
            val locale = currentLocale()
            IdentifyNotice(
                pluralStringResource(
                    if (isVolume) {
                        R.plurals.identify_same_volume
                    } else {
                        R.plurals.identify_owned_volume
                    },
                    owned.size,
                    owned.joinToString { formatVolume(it, locale) }
                )
            ) { JoiningPicture() }
        }
    }
}

@Composable
private fun TitleChoice(form: IdentifyForm, onChange: (IdentifyForm) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visible =
        form.titles.filterIndexed { index, title ->
            showAll || index < VISIBLE_TITLES || title == form.title
        }
    SectionTitle(stringResource(R.string.identify_main_title))
    Column(Modifier.padding(horizontal = ScreenMargin)) {
        NameOptions(visible, form.title) { onChange(form.copy(title = it)) }
        if (visible.size < form.titles.size) {
            TextLink(stringResource(R.string.identify_more_titles)) { showAll = true }
        }
        Text(
            text = stringResource(R.string.identify_title_help),
            modifier = Modifier.padding(top = 8.dp),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalBookColors.current.onBackgroundSoft
        )
    }
}

/** Un enlace alineado con el texto de alrededor. */
@Composable
private fun TextLink(text: String, onClick: () -> Unit) = LinkButton(text, onClick, isInText = true)

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(start = ScreenMargin, top = 20.dp, end = ScreenMargin, bottom = 8.dp)
                .semantics { heading() },
        style = SectionStyle
    )
}

@Preview(name = "Claro", locale = "es", heightDp = 900)
@Preview(
    name = "Oscuro",
    locale = "es",
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Letra grande", locale = "es", heightDp = 900, fontScale = 2f)
@Composable
private fun IdentifyDetailsPreview() {
    val details =
        IdentifyDetails(
            saved =
                previewWork(1, "Make Heroine ga Oosugiru!", "Too Many Losing Heroines!")
                    .copy(coverPath = ""),
            books = listOf(BookToIdentify(1, "m4k3ine001.epub", volumeNumber = 1.0)),
            shelf = emptyList(),
            currentTitle = "makeine",
            keepTitle = false,
            fileCover = ""
        )
    RaccoonTailTheme {
        IdentifyDetailsContent(
            state =
                IdentifyDetailsState(
                    subject =
                        IdentifySubject(
                            title = "makeine",
                            kind = SeriesKind.LIGHT_NOVEL,
                            fileNames = listOf("m4k3ine001.epub"),
                            covers = listOf(SubjectCover(1, ""))
                        ),
                    details = details
                ),
            entryId = 1,
            onBack = {},
            onSave = {},
            frame = { Surface(color = LocalBookColors.current.background, content = it) }
        )
    }
}
