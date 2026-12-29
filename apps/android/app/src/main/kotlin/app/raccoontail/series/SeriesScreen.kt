package app.raccoontail.series

import android.content.res.Configuration
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.PaperMenu
import app.raccoontail.design.PaperMenuItem
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.isMissing
import app.raccoontail.shelf.previewShelf
import app.raccoontail.shelf.shortNumber
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.NoticeHost
import app.raccoontail.ui.components.SmallCoverWidth
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.languageTitle
import app.raccoontail.ui.volumeName

/** Ficha de una serie o de un libro suelto (V07). */
@Composable
fun SeriesScreen(
    seriesId: Long,
    onBack: () -> Unit,
    actions: ShelfActions,
    onIdentify: () -> Unit,
    onFinishSeries: () -> Unit,
    onRemove: (ShelfSeries) -> Unit,
    snackbar: SnackbarHostState,
    viewModel: SeriesViewModel =
        hiltViewModel<SeriesViewModel, SeriesViewModel.Factory> { it.create(seriesId) }
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    SeriesContent(
        uiState = uiState,
        onBack = onBack,
        actions = actions,
        onFavorite = viewModel::setFavorite,
        onIdentify = onIdentify,
        onFinishSeries = onFinishSeries,
        onRemove = onRemove,
        snackbar = snackbar
    )
}

@Composable
private fun SeriesContent(
    uiState: SeriesUiState?,
    onBack: () -> Unit,
    actions: ShelfActions,
    onFavorite: (Boolean) -> Unit,
    onIdentify: () -> Unit,
    onFinishSeries: () -> Unit,
    onRemove: (ShelfSeries) -> Unit,
    snackbar: SnackbarHostState
) {
    val series = uiState?.series
    val listState = rememberLazyListState()
    // El título ya está en la cabecera: arriba solo hace falta cuando esta no se ve.
    val headerIsGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
    Scaffold(
        topBar = {
            BackTopBar(if (headerIsGone) series?.title.orEmpty() else "", onBack) {
                if (series != null) {
                    FavoriteButton(series.isFavorite, onFavorite)
                    SeriesMenu(series, onIdentify, onFinishSeries, onRemove)
                }
            }
        },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        if (uiState == null || series == null) return@Scaffold
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding
        ) {
            item { SeriesHeader(series, uiState.showSpines) }
            item { ReadButton(series, onClick = { actions.onOpen(series, series.currentVolume) }) }
            item {
                val isBook = series.isStandalone
                Text(
                    text =
                        stringResource(
                            if (isBook) R.string.series_book else R.string.series_volumes
                        ),
                    modifier =
                        Modifier
                            .padding(horizontal = ScreenMargin)
                            .padding(top = 20.dp, bottom = 4.dp)
                            .semantics { heading() },
                    style = SectionStyle
                )
            }
            items(series.volumes, key = { it.id }) { volume ->
                VolumeRow(series, volume, actions)
            }
        }
    }
}

@Composable
private fun FavoriteButton(isFavorite: Boolean, onFavorite: (Boolean) -> Unit) {
    IconToggleButton(checked = isFavorite, onCheckedChange = onFavorite) {
        Icon(
            painter =
                painterResource(
                    if (isFavorite) R.drawable.ic_favorite else R.drawable.ic_favorite_border
                ),
            contentDescription =
                stringResource(
                    if (isFavorite) {
                        R.string.series_remove_favorite
                    } else {
                        R.string.series_add_favorite
                    }
                )
        )
    }
}

@Composable
private fun SeriesMenu(
    series: ShelfSeries,
    onIdentify: () -> Unit,
    onFinishSeries: () -> Unit,
    onRemove: (ShelfSeries) -> Unit
) {
    var isOpen by remember { mutableStateOf(false) }
    var isRemoving by rememberSaveable { mutableStateOf(false) }
    // Con los tonos de la app: la ficha todavía no toma los de la obra.
    BookTheme(palette = null) {
        Box {
            IconButton(onClick = { isOpen = true }) {
                Icon(
                    painter = painterResource(R.drawable.ic_more_vert),
                    contentDescription = stringResource(R.string.series_options, series.title)
                )
            }
            if (isOpen) {
                PaperMenu(onDismiss = { isOpen = false }) {
                    PaperMenuItem(stringResource(R.string.series_identify)) {
                        isOpen = false
                        onIdentify()
                    }
                    if (series.status != ReadingStatus.FINISHED) {
                        PaperMenuItem(stringResource(R.string.series_finish)) {
                            isOpen = false
                            onFinishSeries()
                        }
                    }
                    PaperMenuItem(stringResource(R.string.series_remove), isApart = true) {
                        isOpen = false
                        isRemoving = true
                    }
                }
            }
        }
        if (isRemoving) {
            RemoveSeriesDialog(
                series = series,
                onRemove = {
                    isRemoving = false
                    onRemove(series)
                },
                onDismiss = { isRemoving = false }
            )
        }
    }
}

/** Lleva al tomo por el que se va. Con todo leído no aparece: abriría la última página. */
@Composable
private fun ReadButton(series: ShelfSeries, onClick: () -> Unit) {
    if (series.status == ReadingStatus.FINISHED) return
    val volume = series.currentVolume
    val isReading = volume.status == ReadingStatus.READING
    val number = shortNumber(volume)
    Button(
        onClick = onClick,
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = ScreenMargin).padding(top = 16.dp)
    ) {
        Text(
            when {
                number != null && isReading -> stringResource(R.string.series_continue, number)
                number != null -> stringResource(R.string.series_start, number)
                isReading -> stringResource(R.string.series_continue_book)
                else -> stringResource(R.string.series_start_book)
            }
        )
    }
}

/** Un tomo: tocarlo lo abre; mantenerlo pulsado o los tres puntos abren su menú. */
@Composable
private fun VolumeRow(series: ShelfSeries, volume: ShelfVolume, actions: ShelfActions) {
    val name = volumeName(volume.number, withoutNumber = series.title)
    Row(verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .combinedClickable(
                        onLongClickLabel = stringResource(R.string.volume_options),
                        onLongClick = { actions.onMenu(series, volume) },
                        onClick = { actions.onOpen(series, volume) }
                    ).padding(start = ScreenMargin, top = 8.dp, bottom = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            BookCover(volume.coverPath, Modifier.width(SmallCoverWidth), series.title)
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                Text(name, style = MaterialTheme.typography.bodyLarge)
                VolumeStatus(volume)
                if (volume.isMissing) MissingFile()
            }
        }
        IconButton(
            onClick = { actions.onMenu(series, volume) },
            modifier = Modifier.padding(end = 4.dp)
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.volume_options_of, name)
            )
        }
    }
}

/** "Leyendo · 60 % · Español · Inglés". Los idiomas, solo si hay varios archivos. */
@Composable
private fun VolumeStatus(volume: ShelfVolume) {
    val isReading = volume.status == ReadingStatus.READING
    val progression = volume.progression.takeIf { isReading }
    val languages =
        if (volume.files.size > 1) {
            volume.files.mapNotNull { languageTitle(it.language) }.distinct()
        } else {
            emptyList()
        }
    val details = listOfNotNull(statusName(volume.status), progression?.let { formatPercent(it) })
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (volume.status == ReadingStatus.FINISHED) {
            Icon(
                painter = painterResource(R.drawable.ic_check),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        Text(
            text = (details + languages).joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
    if (progression != null) {
        LinearProgressIndicator(
            progress = { progression.toFloat() },
            // El porcentaje ya se lee arriba.
            modifier = Modifier.width(160.dp).height(4.dp).clearAndSetSemantics {},
            trackColor = MaterialTheme.colorScheme.surfaceContainerHighest,
            gapSize = 0.dp,
            drawStopIndicator = {}
        )
    }
}

@Composable
private fun MissingFile() {
    Row(
        horizontalArrangement = Arrangement.spacedBy(6.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_error),
            contentDescription = null,
            modifier = Modifier.size(18.dp),
            tint = MaterialTheme.colorScheme.error
        )
        Text(
            text = stringResource(R.string.series_missing_file),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.error
        )
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun SeriesPreview() {
    RaccoonTailTheme {
        SeriesContent(
            uiState = SeriesUiState(previewShelf().first(), showSpines = true),
            onBack = {},
            actions = ShelfActions(onOpen = { _, _ -> }, onMenu = { _, _ -> }, onSeries = {}),
            onFavorite = {},
            onIdentify = {},
            onFinishSeries = {},
            onRemove = {},
            snackbar = remember { SnackbarHostState() }
        )
    }
}
