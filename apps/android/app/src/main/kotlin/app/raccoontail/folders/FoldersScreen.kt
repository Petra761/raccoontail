package app.raccoontail.folders

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.design.BookTheme
import app.raccoontail.design.ButtonRow
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperDialog
import app.raccoontail.design.PaperMenu
import app.raccoontail.design.PaperMenuItem
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.dashedBorder
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.flight.fliesFromBefore
import app.raccoontail.flight.part
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.NoticeHost
import app.raccoontail.ui.components.rememberDepartures
import kotlin.time.Clock
import kotlin.time.Instant

private const val FALL_MILLIS = 280
private const val MOVE_MILLIS = 260

/** Lo que tarda en salir cada libro de una carpeta recién agregada, y en seguirle el siguiente. */
private const val GROW_MILLIS = 500
private const val GROW_TURN = 130
private const val ALL_GROWN = GROW_MILLIS + GROW_TURN * 8

/** Se pasa un poco y vuelve. */
private val Growing = CubicBezierEasing(0.3f, 0f, 0.4f, 1.3f)
private val Tipping = CubicBezierEasing(0.4f, 0f, 0.4f, 1.4f)

/** Carpetas (V18): las que se vigilan, con su estado. */
@Composable
fun FoldersScreen(
    known: List<WatchedFolder>?,
    entrance: BooksEntrance,
    onBack: () -> Unit,
    viewModel: FoldersViewModel = hiltViewModel()
) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    FolderResultMessage(result, snackbar, onShown = viewModel::onResultShown)
    BackHandler(enabled = hasBackButton(), onBack = onBack)

    // Se guarda aparte porque Android puede cerrar la app mientras se elige la carpeta.
    var folderToReplace by rememberSaveable { mutableStateOf<Long?>(null) }
    val pickFolder = rememberFolderPicker(viewModel::onFolderPicked)
    val pickFolderAgain =
        rememberFolderPicker { treeUri ->
            folderToReplace?.let { viewModel.onFolderPickedAgain(it, treeUri) }
        }

    BookTheme(palette = null) {
        BooksEntranceBox(entrance, LocalBookColors.current.background) {
            FoldersContent(
                folders = folders ?: known,
                snackbar = snackbar,
                onBack = onBack,
                onAdd = pickFolder,
                onChooseAgain = { folder ->
                    folderToReplace = folder.id
                    pickFolderAgain()
                },
                onRemove = viewModel::onRemove
            )
        }
    }
}

@Composable
internal fun FoldersContent(
    folders: List<WatchedFolder>?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onChooseAgain: (WatchedFolder) -> Unit,
    onRemove: (WatchedFolder) -> Unit
) {
    var folderToRemove by remember { mutableStateOf<WatchedFolder?>(null) }
    val listState = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { listState.canScrollBackward } }
    val departures = rememberDepartures<WatchedFolder>(FALL_MILLIS) { it.id }
    val shown = folders?.let(departures::withLeaving)

    Scaffold(
        // El fondo lo pone quien trae las carpetas volando.
        containerColor = Color.Transparent,
        contentColor = LocalBookColors.current.onBackground,
        topBar = {
            Box(Modifier.appearsWithBooks()) {
                BackTopBar(stringResource(R.string.folders_title), onBack, isScrolled)
            }
        },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            state = listState,
            contentPadding =
                PaddingValues(
                    start = 12.dp,
                    top = 12.dp,
                    end = 12.dp,
                    bottom = innerPadding.calculateBottomPadding() + 16.dp
                )
        ) {
            // Todavía no se sabe qué carpetas hay: no se muestra nada.
            if (shown == null) return@LazyColumn
            itemsIndexed(shown, key = { _, folder -> folder.id }) { index, folder ->
                FolderInList(
                    folder = folder,
                    enabled = !departures.isLeaving(folder),
                    onChooseAgain = { onChooseAgain(folder) },
                    onRemove = { folderToRemove = folder },
                    modifier =
                        Modifier
                            .animateItem(
                                fadeInSpec = tween(MOVE_MILLIS),
                                placementSpec = tween(MOVE_MILLIS),
                                // Ya ha caído.
                                fadeOutSpec = null
                            ).falls { departures.progressOf(folder) },
                    cardModifier = Modifier.fliesFromBefore(folder.id, index)
                )
            }
            item(key = "agregar") {
                Column(
                    Modifier
                        .animateItem(
                            fadeInSpec = null,
                            placementSpec = tween(MOVE_MILLIS),
                            fadeOutSpec = null
                        ).appearsAfterBooks()
                        .padding(horizontal = 4.dp)
                ) {
                    FolderToAdd(stringResource(R.string.folders_add), onAdd)
                    Text(
                        text = stringResource(R.string.folders_help),
                        modifier = Modifier.padding(top = 14.dp),
                        color = LocalBookColors.current.onBackgroundSoft,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }

    folderToRemove?.let { folder ->
        RemoveFolderDialog(
            folder = folder,
            onConfirm = {
                folderToRemove = null
                departures.start(folder, shown.orEmpty())
                onRemove(folder)
            },
            onDismiss = { folderToRemove = null }
        )
    }
}

/** Cae hacia un lado y se desvanece. */
private fun Modifier.falls(gone: () -> Float) = graphicsLayer {
    val fallen = EaseIn.transform(gone())
    rotationZ = 6f * fallen
    translationY = 70.dp.toPx() * fallen
    alpha = 1 - fallen
}

@Composable
private fun FolderInList(
    folder: WatchedFolder,
    enabled: Boolean,
    onChooseAgain: () -> Unit,
    onRemove: () -> Unit,
    modifier: Modifier,
    cardModifier: Modifier
) {
    val grown = booksGrown(isScanning = folder.hasAccess && folder.lastScannedAt == null)
    Column(modifier.padding(bottom = 22.dp)) {
        CardFolder(remember(folder) { FolderLook(folder) }, cardModifier, grown) {
            Column(
                Modifier
                    .fillMaxWidth()
                    .then(if (folder.hasAccess) Modifier else Modifier.noAccessMark())
                    .padding(start = 14.dp, top = 10.dp, end = 46.dp, bottom = 11.dp),
                verticalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                Text(folder.name, style = WorkTitleStyle)
                val path = remember(folder.treeUri) { folderPath(folder.treeUri) }
                // La ruta solo ayuda si dice algo más que el nombre.
                if (path != null &&
                    path != folder.name
                ) {
                    FileName(path, Modifier.padding(top = 1.dp))
                }
                if (folder.hasAccess) {
                    Text(
                        text = folderStatus(folder),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                } else {
                    Text(
                        text = stringResource(R.string.folders_no_access),
                        color = MaterialTheme.colorScheme.error,
                        fontWeight = FontWeight.SemiBold,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            FolderMenu(folder.name, enabled, onRemove, Modifier.align(Alignment.TopEnd))
        }
        if (!folder.hasAccess) {
            PaperButton(
                text = stringResource(R.string.folders_choose_again),
                onClick = onChooseAgain,
                modifier =
                    Modifier
                        .appearsAfterBooks()
                        .padding(start = 8.dp, top = 10.dp, end = 8.dp)
                        .fillMaxWidth(),
                isSmall = true,
                enabled = enabled
            )
        }
    }
}

@Composable
private fun Modifier.noAccessMark(): Modifier {
    val color = MaterialTheme.colorScheme.error
    return drawBehind { drawRect(color, size = Size(6.dp.toPx(), size.height)) }
}

/** Mientras se revisa una carpeta, sus libros salen uno detrás de otro. */
@Composable
private fun booksGrown(isScanning: Boolean): (index: Int) -> Float {
    val elapsed = remember { Animatable(if (isScanning) 0f else ALL_GROWN.toFloat()) }
    LaunchedEffect(isScanning) {
        if (isScanning) elapsed.snapTo(0f)
        val left = ALL_GROWN - elapsed.value.toInt()
        elapsed.animateTo(ALL_GROWN.toFloat(), tween(left, easing = LinearEasing))
    }
    return { index ->
        val start = GROW_TURN * index.toFloat()
        Growing.transform(part(elapsed.value, start, start + GROW_MILLIS))
    }
}

/** "124 libros · revisada hoy, 9:40", o que aún se está revisando. */
@Composable
private fun folderStatus(folder: WatchedFolder): String {
    val scannedAt = folder.lastScannedAt ?: return stringResource(R.string.folders_scanning)
    val books = pluralStringResource(R.plurals.folders_books, folder.bookCount, folder.bookCount)
    return stringResource(R.string.folders_status, books, relativeTime(scannedAt))
}

/** Fecha y hora como se dicen: "hoy, 9:40" o "ayer, 9:40". */
@Composable
private fun relativeTime(instant: Instant): String = DateUtils
    .getRelativeDateTimeString(
        LocalContext.current,
        instant.toEpochMilliseconds(),
        DateUtils.DAY_IN_MILLIS,
        DateUtils.WEEK_IN_MILLIS,
        0
    ).toString()

@Composable
private fun FolderMenu(
    folderName: String,
    enabled: Boolean,
    onRemove: () -> Unit,
    modifier: Modifier
) {
    var expanded by remember { mutableStateOf(false) }
    Box(modifier) {
        IconButton(onClick = { expanded = true }, enabled = enabled) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.folders_options, folderName)
            )
        }
        if (expanded) {
            // La etiqueta es clara también en oscuro, pero el menú no.
            BookTheme(palette = null) {
                PaperMenu(onDismiss = { expanded = false }) {
                    PaperMenuItem(stringResource(R.string.folders_remove)) {
                        expanded = false
                        onRemove()
                    }
                }
            }
        }
    }
}

/** Quitar carpeta (V31): dice qué pasa con los libros antes de hacerlo. */
@Composable
private fun RemoveFolderDialog(
    folder: WatchedFolder,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit
) = BookTheme(palette = null) {
    PaperDialog(
        title = stringResource(R.string.folders_remove_title, folder.name),
        onDismiss = onDismiss,
        picture = { FolderLeavesShelf(FolderLook(folder)) },
        buttons = {
            ButtonRow {
                PaperButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    isSmall = true
                )
                ObiButton(
                    text = stringResource(R.string.folders_remove),
                    onClick = onConfirm,
                    isSmall = true
                )
            }
        }
    ) {
        Text(stringResource(R.string.folders_remove_message))
    }
}

/** La carpeta se vence y sus libros se quedan, sin archivo. Es un dibujo. */
@Composable
private fun FolderLeavesShelf(look: FolderLook) {
    val colors = LocalBookColors.current
    val tipped = remember { Animatable(0f) }
    LaunchedEffect(Unit) {
        tipped.animateTo(1f, tween(durationMillis = 340, delayMillis = 200, easing = Tipping))
    }
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.background)
            .clipToBounds()
            .clearAndSetSemantics {}
    ) {
        Row(
            // La carpeta vencida pisa la tabla.
            modifier = Modifier.zIndex(1f).align(Alignment.CenterHorizontally).height(112.dp),
            horizontalArrangement = Arrangement.spacedBy(3.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            repeat(3) { index ->
                Spacer(
                    Modifier
                        .width(24.dp)
                        .height(if (index == 0) 84.dp else 92.dp)
                        .graphicsLayer { alpha = 1 - 0.55f * tipped.value.coerceIn(0f, 1f) }
                        .clip(RoundedCornerShape(topStart = 3.dp, topEnd = 3.dp))
                        .background(look.spineColor(index))
                        .dashedBorder(colors.onBackgroundSoft)
                )
            }
            MiniFolder(
                look = look,
                modifier =
                    Modifier
                        .padding(start = 15.dp)
                        .width(118.dp)
                        .graphicsLayer {
                            rotationZ = 11f * tipped.value
                            translationY = 6.dp.toPx() * tipped.value
                        }
            )
        }
        ShelfBoard(isThick = true)
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FoldersPreview() {
    val storage = "content://com.android.externalstorage.documents/tree/primary%3A"
    RaccoonTailTheme {
        BookTheme(palette = null) {
            FoldersContent(
                folders =
                    listOf(
                        WatchedFolder(
                            1,
                            storage + "Documents%2FLN",
                            "LN",
                            true,
                            124,
                            Clock.System.now()
                        ),
                        WatchedFolder(2, storage + "Manga", "Manga", false, 0, null)
                    ),
                snackbar = remember { SnackbarHostState() },
                onBack = {},
                onAdd = {},
                onChooseAgain = {},
                onRemove = {}
            )
        }
    }
}
