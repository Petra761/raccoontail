package app.raccoontail.series

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.IconToggleButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperMenu
import app.raccoontail.design.PaperMenuItem
import app.raccoontail.design.RibbonMark
import app.raccoontail.design.bookEdge
import app.raccoontail.design.dashedBorder
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.flight.SeriesEntrance
import app.raccoontail.flight.SeriesEntranceBox
import app.raccoontail.flight.appearsAfterCover
import app.raccoontail.flight.coverPlace
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.dottedLine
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

/** Lo que se ve la portada de un tomo cuyo archivo no está. */
private const val MISSING_ALPHA = 0.4f

/**
 * Ficha de una serie o de un libro suelto (V07).
 *
 * @param known lo que ya sabía el estante: se ve mientras se lee de la base de datos.
 */
@Composable
fun SeriesScreen(
    seriesId: Long,
    onBack: () -> Unit,
    actions: ShelfActions,
    onIdentify: () -> Unit,
    onFinishSeries: () -> Unit,
    onRemove: (ShelfSeries) -> Unit,
    snackbar: SnackbarHostState,
    entrance: SeriesEntrance,
    known: SeriesUiState?,
    viewModel: SeriesViewModel =
        hiltViewModel<SeriesViewModel, SeriesViewModel.Factory> { it.create(seriesId) }
) {
    val loaded by viewModel.uiState.collectAsStateWithLifecycle()
    val uiState = loaded ?: known
    val animates = systemAnimationsEnabled()
    val leave = {
        uiState?.let { entrance.leave(it.series.currentVolume.id, animates) }
        onBack()
    }
    BackHandler(enabled = hasBackButton(), onBack = leave)
    SeriesEntranceBox(
        entrance = entrance,
        cover = uiState?.let { { FlyingHeaderCover(it.series) } }
    ) {
        SeriesContent(
            uiState = uiState,
            onBack = leave,
            actions = actions,
            onFavorite = viewModel::setFavorite,
            onIdentify = onIdentify,
            onFinishSeries = onFinishSeries,
            onRemove = onRemove,
            snackbar = snackbar
        )
    }
}

/** Toda la ficha toma los colores del tomo por el que se va. */
@Composable
internal fun SeriesContent(
    uiState: SeriesUiState?,
    onBack: () -> Unit,
    actions: ShelfActions,
    onFavorite: (Boolean) -> Unit,
    onIdentify: () -> Unit,
    onFinishSeries: () -> Unit,
    onRemove: (ShelfSeries) -> Unit,
    snackbar: SnackbarHostState
) {
    val current = uiState?.series?.currentVolume
    BookTheme(rememberBookPalette(current?.spineColor, current?.accentColor)) {
        SlowBackground {
            val series = uiState?.series
            val listState = rememberLazyListState()
            // El título ya está en la cabecera: arriba solo hace falta cuando esta no se ve.
            val headerIsGone by remember { derivedStateOf { listState.firstVisibleItemIndex > 0 } }
            Scaffold(
                containerColor = LocalBookColors.current.background,
                topBar = {
                    Box(Modifier.appearsAfterCover(slides = false)) {
                        BackTopBar(
                            title = if (headerIsGone) series?.title.orEmpty() else "",
                            onBack = onBack,
                            isScrolled = headerIsGone,
                            titleStyle = WorkTitleStyle
                        ) {
                            if (series != null) {
                                FavoriteButton(series.isFavorite, onFavorite)
                                SeriesMenu(series, onIdentify, onFinishSeries, onRemove)
                            }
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
                    item {
                        ReadButton(
                            series = series,
                            onClick = { actions.onOpen(series, series.currentVolume) },
                            modifier = Modifier.appearsAfterCover()
                        )
                    }
                    item {
                        val isBook = series.isStandalone
                        Text(
                            text =
                                stringResource(
                                    if (isBook) R.string.series_book else R.string.series_volumes
                                ),
                            modifier =
                                Modifier
                                    .appearsAfterCover()
                                    .padding(horizontal = ScreenMargin)
                                    .padding(top = 22.dp, bottom = 2.dp)
                                    .semantics { heading() },
                            style = SectionStyle
                        )
                    }
                    items(series.volumes, key = { it.id }) { volume ->
                        VolumeRow(series, volume, actions, Modifier.appearsAfterCover())
                    }
                }
            }
        }
    }
}

/** Al cambiar la portada cambian los colores: el fondo pasa del uno al otro poco a poco. */
@Composable
private fun SlowBackground(content: @Composable () -> Unit) {
    val colors = LocalBookColors.current
    val background by animateColorAsState(colors.background, tween(350), label = "fondo")
    CompositionLocalProvider(LocalBookColors provides colors.copy(background = background)) {
        content()
    }
}

/** Al marcarlo, el corazón da un latido. */
@Composable
private fun FavoriteButton(isFavorite: Boolean, onFavorite: (Boolean) -> Unit) {
    val size = remember { Animatable(1f) }
    var wasFavorite by remember { mutableStateOf(isFavorite) }
    LaunchedEffect(isFavorite) {
        if (isFavorite && !wasFavorite) {
            size.snapTo(0.5f)
            size.animateTo(1f, spring(dampingRatio = 0.45f, stiffness = 500f))
        }
        wasFavorite = isFavorite
    }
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
                ),
            modifier =
                Modifier.size(28.dp).graphicsLayer {
                    scaleX = size.value
                    scaleY = size.value
                },
            tint =
                LocalBookColors.current.run { if (isFavorite) mark else onBackground }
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

/** Lleva al tomo por el que se va. Con todo leído no aparece: abriría la última página. */
@Composable
private fun ReadButton(series: ShelfSeries, onClick: () -> Unit, modifier: Modifier) {
    if (series.status == ReadingStatus.FINISHED) return
    val volume = series.currentVolume
    val isReading = volume.status == ReadingStatus.READING
    val number = shortNumber(volume)
    ObiButton(
        text =
            when {
                number != null && isReading -> stringResource(R.string.series_continue, number)
                number != null -> stringResource(R.string.series_start, number)
                isReading -> stringResource(R.string.series_continue_book)
                else -> stringResource(R.string.series_start_book)
            },
        onClick = onClick,
        modifier =
            modifier.fillMaxWidth().padding(horizontal = ScreenMargin).padding(top = 16.dp)
    )
}

/** Un tomo: tocarlo lo abre; mantenerlo pulsado o los tres puntos abren su menú. */
@Composable
private fun VolumeRow(
    series: ShelfSeries,
    volume: ShelfVolume,
    actions: ShelfActions,
    modifier: Modifier
) {
    val name = volumeName(volume.number, withoutNumber = series.title)
    Row(modifier, verticalAlignment = Alignment.CenterVertically) {
        Row(
            modifier =
                Modifier
                    .weight(1f)
                    .combinedClickable(
                        onLongClickLabel = stringResource(R.string.volume_options),
                        onLongClick = { actions.onMenu(series, volume) },
                        onClick = { actions.onOpen(series, volume) }
                    ).padding(start = ScreenMargin, top = 10.dp, bottom = 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            VolumeCover(volume, series.title)
            Column(Modifier.weight(1f)) {
                VolumeLine(volume, name, isLong = series.isStandalone)
                VolumeDetails(volume)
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

/** Su portada: con una cinta si se está leyendo y a trazos si falta el archivo. */
@Composable
private fun VolumeCover(volume: ShelfVolume, title: String) {
    Box(Modifier.coverPlace(volume.id)) {
        BookCover(
            path = volume.coverPath,
            modifier =
                if (volume.isMissing) {
                    Modifier
                        .width(SmallCoverWidth)
                        .dashedBorder(LocalBookColors.current.onBackgroundSoft)
                        .alpha(MISSING_ALPHA)
                } else {
                    Modifier.width(SmallCoverWidth).bookEdge()
                },
            title = title
        )
        if (volume.status == ReadingStatus.READING) {
            RibbonMark(
                height = 34.dp,
                modifier = Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = (-4).dp),
                width = 13.dp,
                color = Paper
            )
        }
    }
}

/**
 * "Tomo 2 ....... 60 %", como en un índice. Con la letra grande o [isLong], en dos líneas.
 */
@Composable
private fun VolumeLine(volume: ShelfVolume, name: String, isLong: Boolean) {
    val colors = LocalBookColors.current
    val title: @Composable (Modifier) -> Unit = {
        Text(name, it, style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 22.sp))
    }
    val status: @Composable () -> Unit = {
        if (volume.status == ReadingStatus.READING) {
            Text(
                text = formatPercent(volume.progression ?: 0.0),
                fontFamily = DisplayFont,
                fontSize = 15.sp,
                lineHeight = 21.sp
            )
        } else {
            Text(statusName(volume.status), color = colors.onBackgroundSoft, style = LabelStyle)
        }
    }
    if (isLong || LocalDensity.current.fontScale > LARGE_TEXT) {
        title(Modifier)
        status()
    } else {
        Row(verticalAlignment = Alignment.CenterVertically) {
            title(Modifier)
            Spacer(
                Modifier
                    .weight(1f)
                    .padding(horizontal = 8.dp)
                    .height(3.dp)
                    .dottedLine(colors.line)
            )
            status()
        }
    }
}

/** "Leyendo · Español · Inglés" y cuánto se lleva. Los idiomas, solo si hay varios archivos. */
@Composable
private fun VolumeDetails(volume: ShelfVolume) {
    val isReading = volume.status == ReadingStatus.READING
    val languages =
        if (volume.files.size > 1) {
            volume.files.mapNotNull { languageTitle(it.language) }.distinct()
        } else {
            emptyList()
        }
    val details = listOfNotNull(statusName(volume.status).takeIf { isReading }) + languages
    if (details.isNotEmpty()) {
        Text(
            text = details.joinToString(" · "),
            style = MaterialTheme.typography.bodyMedium,
            color = LocalBookColors.current.onBackgroundSoft
        )
    }
    if (isReading) ReadBar((volume.progression ?: 0.0).toFloat())
}

/** Cuánto se ha leído. TalkBack ya lo dice con el porcentaje. */
@Composable
private fun ReadBar(read: Float) {
    val colors = LocalBookColors.current
    Spacer(
        Modifier
            .padding(top = 6.dp)
            .widthIn(max = 190.dp)
            .fillMaxWidth()
            .height(6.dp)
            .clip(RoundedCornerShape(2.dp))
            .drawBehind {
                drawRect(colors.remaining)
                drawRect(colors.mark, size = size.copy(width = size.width * read))
            }
    )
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
            color = MaterialTheme.colorScheme.error,
            fontWeight = FontWeight.SemiBold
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
