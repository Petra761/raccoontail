package app.raccoontail.main

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.ui.components.AnimatedLogo
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.CenteredMessage
import app.raccoontail.ui.components.SmallCoverWidth
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.theme.RaccoonTailTheme
import app.raccoontail.ui.volumeSummary

/** Margen a los lados de todo el contenido de la pantalla. */
private val ScreenMargin = 16.dp

/** Alto mínimo de lo que se toca, como pide Material 3. */
private val MinTouchHeight = 48.dp

/**
 * Pantalla principal (V01 a V04): lo que falta para tener biblioteca o, si ya la hay, el
 * aviso de revisión, "Continúa leyendo" y el estante.
 *
 * El estante es provisional: una lista por título. Faltan los filtros, el cambio de vista y
 * el mini reproductor. Las pestañas Todo, Libros y Manga
 * llegan con el manga (decisión 3 de docs/interfaz-y-navegacion.md) y van sobre el estante.
 */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MainScreen(
    content: MainContent,
    lastBookTitle: String?,
    snackbar: SnackbarHostState,
    onChooseFolderClick: () -> Unit,
    onFoldersClick: () -> Unit,
    onOpenBookClick: () -> Unit,
    onLastBookClick: () -> Unit,
    onSearchClick: () -> Unit,
    onSettingsClick: () -> Unit,
    onReviewClick: () -> Unit,
    onSeriesClick: (seriesId: Long) -> Unit,
    modifier: Modifier = Modifier,
    continueReading: List<ReadingSeries> = emptyList(),
    shelf: List<ShelfSeries> = emptyList()
) {
    Scaffold(
        modifier = modifier,
        topBar = {
            TopAppBar(
                title = { Text(stringResource(R.string.app_name)) },
                actions = {
                    IconButton(onClick = onSearchClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_search),
                            contentDescription = stringResource(R.string.main_search)
                        )
                    }
                    IconButton(onClick = onSettingsClick) {
                        Icon(
                            painter = painterResource(R.drawable.ic_settings),
                            contentDescription = stringResource(R.string.main_settings)
                        )
                    }
                }
            )
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        // Todo se desplaza junto. innerPadding deja libre la barra superior y
        // las del sistema (la app se dibuja de borde a borde, ver MainActivity).
        LazyColumn(modifier = Modifier.fillMaxSize(), contentPadding = innerPadding) {
            item {
                OpenBookActions(
                    lastBookTitle = lastBookTitle,
                    onOpenBookClick = onOpenBookClick,
                    onLastBookClick = onLastBookClick
                )
            }
            when (content) {
                is MainContent.Loading -> Unit

                is MainContent.NoFolders -> item { NoFoldersMessage(onChooseFolderClick) }

                is MainContent.FirstScan -> item { FirstScanMessage(content) }

                is MainContent.NoBooks ->
                    item { NoBooksMessage(content.folderName, onChooseFolderClick) }

                is MainContent.Library -> {
                    content.folderWithoutAccess?.let { folderName ->
                        item { NoAccessNotice(folderName, onClick = onFoldersClick) }
                    }
                    content.reviewNotice?.let { notice ->
                        item { ReviewNoticeCard(notice, onClick = onReviewClick) }
                    }
                    if (continueReading.isNotEmpty()) {
                        item { SectionTitle(stringResource(R.string.main_continue_reading)) }
                        item { ContinueReadingRow(continueReading) }
                    }
                    item { SectionTitle(stringResource(R.string.main_shelf)) }
                    if (shelf.isEmpty()) item { EmptyShelf() }
                    items(shelf, key = { series -> series.id }) { series ->
                        ShelfRow(series = series, onClick = { onSeriesClick(series.id) })
                    }
                }
            }
        }
    }
}

/**
 * Botones provisionales para probar el lector: elegir un EPUB a mano y volver al
 * último. Se quitan cuando los libros salgan de la biblioteca.
 */
@Composable
private fun OpenBookActions(
    lastBookTitle: String?,
    onOpenBookClick: () -> Unit,
    onLastBookClick: () -> Unit
) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (lastBookTitle != null) {
            Button(onClick = onLastBookClick, modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = stringResource(R.string.main_resume_book, lastBookTitle),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        OutlinedButton(onClick = onOpenBookClick, modifier = Modifier.fillMaxWidth()) {
            Text(stringResource(R.string.main_open_book))
        }
    }
}

/** Primera vez (V02): qué hacer para tener libros. */
@Composable
private fun NoFoldersMessage(onChooseFolderClick: () -> Unit) {
    CenteredMessage(
        title = stringResource(R.string.main_no_folders_title),
        message = stringResource(R.string.main_no_folders),
        image = { FolderImage() },
        action = {
            Button(onClick = onChooseFolderClick) {
                Text(stringResource(R.string.main_choose_folder))
            }
        }
    )
}

/** Primera revisión (V03): por dónde va. */
@Composable
private fun FirstScanMessage(scan: MainContent.FirstScan) {
    CenteredMessage(
        title = stringResource(R.string.main_first_scan_title, scan.folderName),
        message = stringResource(R.string.main_first_scan),
        image = { AnimatedLogo(Modifier.width(120.dp)) },
        action = {
            if (scan.total == 0) {
                LinearProgressIndicator()
            } else {
                LinearProgressIndicator(progress = { scan.done.toFloat() / scan.total })
                Text(
                    pluralStringResource(
                        R.plurals.main_first_scan_count,
                        scan.total,
                        scan.done,
                        scan.total
                    )
                )
            }
        }
    )
}

/** Carpeta sin EPUB (V04): por qué no hay libros y qué hacer. */
@Composable
private fun NoBooksMessage(folderName: String?, onChooseFolderClick: () -> Unit) {
    CenteredMessage(
        title =
            if (folderName == null) {
                stringResource(R.string.main_no_books_title_several)
            } else {
                stringResource(R.string.main_no_books_title, folderName)
            },
        message = stringResource(R.string.main_no_books),
        image = { FolderImage() },
        action = {
            Button(onClick = onChooseFolderClick) {
                Text(stringResource(R.string.main_choose_other_folder))
            }
        }
    )
}

@Composable
private fun FolderImage() {
    Icon(
        painter = painterResource(R.drawable.ic_folder),
        contentDescription = null,
        modifier = Modifier.size(48.dp),
        tint = MaterialTheme.colorScheme.primary
    )
}

/** Aviso de que hay algo por revisar. Tocarlo abre la revisión. */
@Composable
private fun ReviewNoticeCard(notice: ReviewNotice, onClick: () -> Unit) {
    val text =
        when (notice) {
            is ReviewNotice.NewBooks -> R.plurals.main_review_notice
            is ReviewNotice.Suggestions -> R.plurals.main_suggestion_notice
        }
    Notice(
        // El primer count elige singular o plural; el segundo es el número que se
        // escribe en el texto.
        text = pluralStringResource(text, notice.count, notice.count),
        containerColor = MaterialTheme.colorScheme.secondaryContainer,
        contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        onClick = onClick
    )
}

/** Aviso de que una carpeta ya no se puede leer. Tocarlo abre las carpetas. */
@Composable
private fun NoAccessNotice(folderName: String, onClick: () -> Unit) {
    Notice(
        text = stringResource(R.string.main_no_access_notice, folderName),
        containerColor = MaterialTheme.colorScheme.errorContainer,
        contentColor = MaterialTheme.colorScheme.onErrorContainer,
        onClick = onClick
    )
}

@Composable
private fun Notice(text: String, containerColor: Color, contentColor: Color, onClick: () -> Unit) {
    Card(
        onClick = onClick,
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin, vertical = 8.dp),
        colors =
            CardDefaults.cardColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Row(
            modifier =
                Modifier
                    .heightIn(min = MinTouchHeight)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text = text, modifier = Modifier.weight(1f))
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null
            )
        }
    }
}

/** El estante todavía no tiene series aprobadas. */
@Composable
private fun EmptyShelf() {
    Text(
        text = stringResource(R.string.main_shelf_empty),
        modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun SectionTitle(text: String) {
    Text(
        text = text,
        // heading() deja que TalkBack salte de una sección a otra.
        modifier =
            Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp).semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

/** Tarjetas de las series en curso. Se deslizan de lado. */
@Composable
private fun ContinueReadingRow(readingSeries: List<ReadingSeries>) {
    LazyRow(
        contentPadding = PaddingValues(horizontal = ScreenMargin),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        items(readingSeries, key = { series -> series.seriesId }) { series ->
            ReadingCard(series)
        }
    }
}

/** Serie en curso. Tocarla abrirá el lector cuando exista. */
@Composable
private fun ReadingCard(series: ReadingSeries) {
    Card(
        modifier = Modifier.width(240.dp),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            )
    ) {
        Column(
            modifier = Modifier.padding(16.dp),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(
                text = series.title,
                style = MaterialTheme.typography.titleMedium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            Text(
                text =
                    stringResource(
                        R.string.main_volume_progress,
                        series.volumeNumber,
                        formatPercent(series.progress.toDouble())
                    ),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

/** Fila de una serie del estante. Tocar el nombre abre su ficha. */
@Composable
private fun ShelfRow(series: ShelfSeries, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = MinTouchHeight)
                .padding(horizontal = ScreenMargin, vertical = 8.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(
            series.volumes.firstNotNullOfOrNull { it.coverPath },
            Modifier.width(SmallCoverWidth)
        )
        Column(Modifier.weight(1f)) {
            Text(text = series.title, style = MaterialTheme.typography.bodyLarge)
            series.secondTitle?.let {
                Text(text = it, style = MaterialTheme.typography.bodyMedium)
            }
            volumeSummary(series.volumes.map { it.number })?.let { volumes ->
                Text(
                    text = volumes.replaceFirstChar { it.uppercase() },
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Un ejemplo de cada estado de la pantalla. */
private class PreviewContents : PreviewParameterProvider<MainContent> {
    override val values =
        sequenceOf(
            MainContent.NoFolders,
            MainContent.FirstScan("Light novels", done = 40, total = 124),
            MainContent.NoBooks("Documentos"),
            MainContent.Library(newBookCount = 3, folderWithoutAccess = "Manga")
        )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MainScreenPreview(@PreviewParameter(PreviewContents::class) content: MainContent) {
    RaccoonTailTheme {
        MainScreen(
            content = content,
            lastBookTitle = "Libro de ejemplo",
            snackbar = remember { SnackbarHostState() },
            onChooseFolderClick = {},
            onFoldersClick = {},
            onOpenBookClick = {},
            onLastBookClick = {},
            onSearchClick = {},
            onSettingsClick = {},
            onReviewClick = {},
            onSeriesClick = {},
            continueReading =
                listOf(
                    ReadingSeries(1, "Serie de ejemplo A", volumeNumber = 2, progress = 0.6f),
                    ReadingSeries(2, "Serie de ejemplo B", volumeNumber = 5, progress = 0.15f)
                ),
            shelf =
                listOf(
                    ShelfSeries(
                        id = 1,
                        title = "Serie de ejemplo A",
                        otherTitles = emptyList(),
                        kind = SeriesKind.LIGHT_NOVEL,
                        secondTitle = "Example Series A",
                        volumes = List(3) { ShelfVolume(it.toLong(), it + 1.0, emptyList()) }
                    )
                )
        )
    }
}
