package app.raccoontail.identify

import android.content.res.Configuration
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.consumeWindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesByTitle
import app.raccoontail.domain.SeriesKind
import app.raccoontail.navigation.IdentifyRoute
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.VolumeField
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.formatVolume
import app.raccoontail.ui.kindName
import app.raccoontail.ui.theme.RaccoonTailTheme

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
 * del estante solo se elige el nombre.
 */
@Composable
fun IdentifyDetailsScreen(
    target: IdentifyRoute,
    entryId: Long,
    onBack: () -> Unit,
    onFilesSaved: () -> Unit,
    onSaveSeries: (seriesId: Long, title: String) -> Unit,
    viewModel: IdentifyDetailsViewModel =
        hiltViewModel<IdentifyDetailsViewModel, IdentifyDetailsViewModel.Factory> {
            it.create(target, entryId)
        }
) {
    val details by viewModel.details.collectAsStateWithLifecycle()
    val isGone by viewModel.isGone.collectAsStateWithLifecycle()
    LaunchedEffect(isGone) { if (isGone) onBack() }

    IdentifyDetailsContent(
        details = details,
        onBack = onBack,
        onSave = { form ->
            val series = details?.series
            if (series != null) {
                onSaveSeries(series.id, form.title)
            } else {
                viewModel.saveFiles(form, onFilesSaved)
            }
        }
    )
}

@Composable
private fun IdentifyDetailsContent(
    details: IdentifyDetails?,
    onBack: () -> Unit,
    onSave: (IdentifyForm) -> Unit
) {
    Scaffold(
        topBar = { BackTopBar(details?.saved?.work?.mainTitle.orEmpty(), onBack) }
    ) { innerPadding ->
        if (details == null) {
            LoadingWork(Modifier.padding(innerPadding))
            return@Scaffold
        }
        val locale = currentLocale()
        var form by rememberSaveable(stateSaver = IdentifyFormSaver) {
            mutableStateOf(
                identifyForm(
                    work = details.saved.work,
                    currentTitle = details.currentTitle,
                    books = details.books,
                    locale = locale,
                    hasFileCover = details.fileCover != null,
                    keepTitle = details.isSameWork
                )
            )
        }
        Column(
            modifier =
                Modifier
                    .padding(innerPadding)
                    // El teclado no tapa el botón de guardar.
                    .consumeWindowInsets(innerPadding)
                    .imePadding()
                    .fillMaxSize()
        ) {
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .verticalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(24.dp)
            ) {
                WorkSummary(details.saved.work)
                Notices(details, form)
                TitleChoice(form, onChange = { form = it })
                if (details.books.isNotEmpty()) {
                    VolumeFields(details.books, form, onChange = { form = it })
                }
                val catalogCover = details.saved.coverPath
                if (details.fileCover != null && catalogCover != null) {
                    CoverFields(
                        fileCover = details.fileCover,
                        catalogCover = catalogCover,
                        form = form,
                        onChange = { form = it }
                    )
                }
            }
            Button(
                onClick = { onSave(form) },
                modifier = Modifier.fillMaxWidth().padding(16.dp),
                enabled = form.canSave
            ) {
                Text(stringResource(R.string.edit_save))
            }
        }
    }
}

@Composable
private fun LoadingWork(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth().padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = stringResource(R.string.identify_loading),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        LinearProgressIndicator(Modifier.fillMaxWidth())
    }
}

/** Qué obra es y de dónde salen sus datos. Los catálogos piden el enlace. */
@Composable
private fun WorkSummary(work: CatalogWork) {
    val uriHandler = LocalUriHandler.current
    Column {
        Text(
            text =
                (listOf(kindName(work.kind)) + work.authors + listOfNotNull(work.year?.toString()))
                    .joinToString(" · "),
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        val credit = stringResource(R.string.identify_credit, catalogName(work.source))
        val url = work.pageUrl
        if (url == null) {
            Text(credit, style = MaterialTheme.typography.bodyMedium)
        } else {
            TextButton(
                onClick = {
                    try {
                        uriHandler.openUri(url)
                    } catch (_: IllegalArgumentException) {
                        // Sin navegador instalado no hay nada que abrir.
                    }
                },
                contentPadding = PaddingValues(0.dp)
            ) {
                Text(credit)
            }
        }
    }
}

/** Avisa antes de guardar si la serie o el tomo ya están en el estante. */
@Composable
private fun Notices(details: IdentifyDetails, form: IdentifyForm) {
    details.seriesToJoin?.let {
        Notice(stringResource(R.string.identify_joins, it.title))
    }
    val work = details.saved.work
    val known =
        SeriesByTitle(details.shelf).find(form.title, work.kind, details.saved.id, work.source)
    val owned =
        form.volumeNumbers.values
            .filterNotNull()
            .distinct()
            .filter { number -> known?.volumes.orEmpty().any { it.number == number } }
    if (owned.isNotEmpty()) {
        val locale = currentLocale()
        Notice(
            pluralStringResource(
                R.plurals.identify_owned_volume,
                owned.size,
                owned.joinToString { formatVolume(it, locale) }
            )
        )
    }
}

@Composable
private fun Notice(text: String) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.medium,
        color = MaterialTheme.colorScheme.tertiaryContainer
    ) {
        Text(text, Modifier.padding(16.dp))
    }
}

@Composable
private fun TitleChoice(form: IdentifyForm, onChange: (IdentifyForm) -> Unit) {
    var showAll by rememberSaveable { mutableStateOf(false) }
    val visible =
        form.titles.filterIndexed { index, title ->
            showAll || index < VISIBLE_TITLES || title == form.title
        }
    Section(stringResource(R.string.identify_main_title)) {
        Column(Modifier.selectableGroup()) {
            for (title in visible) {
                Row(
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                            .selectable(
                                selected = title == form.title,
                                role = Role.RadioButton,
                                onClick = { onChange(form.copy(title = title)) }
                            ),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    // null: el toque lo recibe toda la fila.
                    RadioButton(selected = title == form.title, onClick = null)
                    Text(title, Modifier.weight(1f))
                }
            }
        }
        if (visible.size < form.titles.size) {
            TextButton(onClick = { showAll = true }) {
                Text(stringResource(R.string.identify_more_titles))
            }
        }
        Text(
            text = stringResource(R.string.identify_title_help),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun VolumeFields(
    books: List<PendingBook>,
    form: IdentifyForm,
    onChange: (IdentifyForm) -> Unit
) {
    Column(verticalArrangement = Arrangement.spacedBy(16.dp)) {
        for (book in books) {
            Column {
                FileName(book.fileName)
                VolumeField(
                    volume = form.volumes[book.fileId].orEmpty(),
                    onChange = { onChange(form.withVolume(book.fileId, it)) }
                )
            }
        }
    }
}

@Composable
private fun CoverFields(
    fileCover: String,
    catalogCover: String,
    form: IdentifyForm,
    onChange: (IdentifyForm) -> Unit
) {
    Section(stringResource(R.string.identify_cover)) {
        Row(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            CoverOption(
                path = fileCover,
                name = stringResource(R.string.identify_cover_file),
                isSelected = form.cover == CoverChoice.FILE,
                onClick = { onChange(form.copy(cover = CoverChoice.FILE)) }
            )
            CoverOption(
                path = catalogCover,
                name = stringResource(R.string.identify_cover_catalog),
                isSelected = form.cover == CoverChoice.CATALOG,
                onClick = { onChange(form.copy(cover = CoverChoice.CATALOG)) }
            )
        }
    }
}

@Composable
private fun CoverOption(path: String, name: String, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        modifier =
            Modifier.selectable(
                selected = isSelected,
                role = Role.RadioButton,
                onClick = onClick
            ),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Surface(
            shape = MaterialTheme.shapes.small,
            border =
                if (isSelected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null
        ) {
            BookCover(path, Modifier.padding(6.dp).width(96.dp))
        }
        Row(verticalAlignment = Alignment.CenterVertically) {
            RadioButton(selected = isSelected, onClick = null, Modifier.padding(8.dp))
            Text(name)
        }
    }
}

@Composable
private fun Section(title: String, content: @Composable ColumnScope.() -> Unit) {
    Column {
        Text(
            text = title,
            modifier = Modifier.semantics { heading() },
            style = MaterialTheme.typography.titleMedium
        )
        content()
    }
}

@Preview(name = "Claro", locale = "es", heightDp = 900)
@Preview(
    name = "Oscuro",
    locale = "es",
    heightDp = 900,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun IdentifyDetailsPreview() {
    RaccoonTailTheme {
        IdentifyDetailsContent(
            details =
                IdentifyDetails(
                    saved =
                        previewWork(1, "Make Heroine ga Oosugiru!", "Too Many Losing Heroines!")
                            .copy(coverPath = ""),
                    books =
                        listOf(
                            PendingBook(
                                fileId = 1,
                                uri = "",
                                fileName = "m4k3ine001.epub",
                                title = "makeine",
                                volumeNumber = 1.0,
                                kind = SeriesKind.LIGHT_NOVEL
                            )
                        ),
                    series = null,
                    shelf = emptyList(),
                    fileCover = ""
                ),
            onBack = {},
            onSave = {}
        )
    }
}
