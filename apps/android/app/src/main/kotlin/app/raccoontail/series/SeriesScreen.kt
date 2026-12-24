package app.raccoontail.series

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.SmallCoverWidth
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.languageTitle
import app.raccoontail.ui.theme.RaccoonTailTheme
import app.raccoontail.ui.volumeName

/**
 * Ficha de serie (V07). Por ahora es la lista de sus tomos en orden: tocar uno lo abre. Los
 * estados y las acciones de cada tomo llegan con la biblioteca.
 */
@Composable
fun SeriesScreen(
    seriesId: Long,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    onIdentify: () -> Unit,
    snackbar: SnackbarHostState,
    viewModel: SeriesViewModel =
        hiltViewModel<SeriesViewModel, SeriesViewModel.Factory> { it.create(seriesId) }
) {
    val series by viewModel.series.collectAsStateWithLifecycle()
    SeriesContent(series, onBack, onBookClick, onIdentify, snackbar)
}

@Composable
private fun SeriesContent(
    series: ShelfSeries?,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    onIdentify: () -> Unit,
    snackbar: SnackbarHostState
) {
    Scaffold(
        topBar = {
            BackTopBar(series?.title.orEmpty(), onBack) {
                if (series != null) SeriesMenu(series.title, onIdentify)
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding)) {
            if (series == null) return@LazyColumn
            series.secondTitle?.let { secondTitle ->
                item {
                    Text(
                        text = secondTitle,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            for (volume in series.volumes) {
                // Con varios archivos, cada uno en su fila: se elige por el idioma.
                items(volume.files, key = { it.fileId }) { file ->
                    FileRow(
                        name = volumeName(volume.number, withoutNumber = series.title),
                        coverPath = volume.coverPath,
                        file = file,
                        showLanguage = volume.files.size > 1,
                        onClick = { onBookClick(file.uri) }
                    )
                    HorizontalDivider()
                }
            }
        }
    }
}

@Composable
private fun SeriesMenu(title: String, onIdentify: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.series_options, title)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.series_identify)) },
                onClick = {
                    expanded = false
                    onIdentify()
                }
            )
        }
    }
}

@Composable
private fun FileRow(
    name: String,
    coverPath: String?,
    file: ShelfFile,
    showLanguage: Boolean,
    onClick: () -> Unit
) {
    val language = if (showLanguage) languageTitle(file.language) ?: file.fileName else null
    val status =
        if (file.isMissing) {
            stringResource(R.string.series_missing_file)
        } else {
            file.progression?.let { formatPercent(it) }
        }
    val details = listOfNotNull(language, status).joinToString(" · ")
    ListItem(
        modifier = Modifier.clickable(enabled = !file.isMissing, onClick = onClick),
        leadingContent = { BookCover(coverPath, Modifier.width(SmallCoverWidth)) },
        supportingContent = if (details.isEmpty()) null else ({ Text(details) })
    ) {
        Text(name)
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SeriesPreview() {
    fun file(id: Long, language: String, progression: Double?, isMissing: Boolean = false) =
        ShelfFile(id, "$id", "$id.epub", language, isMissing, progression, null, 0)
    RaccoonTailTheme {
        SeriesContent(
            series =
                ShelfSeries(
                    id = 1,
                    title = "Serie de ejemplo",
                    otherTitles = emptyList(),
                    kind = SeriesKind.LIGHT_NOVEL,
                    secondTitle = "Example Series",
                    volumes =
                        listOf(
                            ShelfVolume(1, 1.0, listOf(file(1, "es", 1.0))),
                            ShelfVolume(2, 2.0, listOf(file(2, "es", 0.6), file(3, "en", null))),
                            ShelfVolume(3, 2.5, listOf(file(4, "es", null, isMissing = true)))
                        )
                ),
            onBack = {},
            onBookClick = {},
            onIdentify = {},
            snackbar = remember { SnackbarHostState() }
        )
    }
}
