package app.raccoontail.ignored

import android.content.res.Configuration
import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.tween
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.zIndex
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LARGE_TEXT
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperButton
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.emptySpot
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.BooksEntranceBox
import app.raccoontail.flight.appearsAfterBooks
import app.raccoontail.flight.appearsWithBooks
import app.raccoontail.flight.fliesFromBefore
import app.raccoontail.flight.part
import app.raccoontail.navigation.hasBackButton
import app.raccoontail.review.jump
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.rememberDepartures

private const val COLUMNS = 2
private const val JUMP_MILLIS = 420
private const val MOVE_MILLIS = 260

/** Archivos ignorados (V19): por qué lo están y cómo devolverlos a la revisión. */
@Composable
fun IgnoredFilesScreen(
    known: List<IgnoredFile>?,
    entrance: BooksEntrance,
    onBack: () -> Unit,
    viewModel: IgnoredFilesViewModel = hiltViewModel()
) {
    val files by viewModel.files.collectAsStateWithLifecycle()
    BackHandler(enabled = hasBackButton(), onBack = onBack)
    BookTheme(palette = null) {
        BooksEntranceBox(entrance, LocalBookColors.current.background) {
            IgnoredFilesContent(files ?: known, onBack, viewModel::onRestore)
        }
    }
}

@Composable
internal fun IgnoredFilesContent(
    files: List<IgnoredFile>?,
    onBack: () -> Unit,
    onRestore: (IgnoredFile) -> Unit
) {
    val gridState = rememberLazyGridState()
    val isScrolled by remember { derivedStateOf { gridState.canScrollBackward } }
    val columns = if (LocalDensity.current.fontScale > LARGE_TEXT) 1 else COLUMNS
    val departures = rememberDepartures<IgnoredFile>(JUMP_MILLIS) { it.fileId }
    val shown = files?.let(departures::withLeaving)
    Scaffold(
        // El fondo lo pone quien trae los libros volando.
        containerColor = Color.Transparent,
        contentColor = LocalBookColors.current.onBackground,
        topBar = {
            Box(Modifier.appearsWithBooks()) {
                BackTopBar(stringResource(R.string.ignored_title), onBack, isScrolled)
            }
        }
    ) { innerPadding ->
        LazyVerticalGrid(
            columns = GridCells.Fixed(columns),
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            state = gridState,
            contentPadding =
                PaddingValues(
                    start = ScreenMargin,
                    top = 12.dp,
                    end = ScreenMargin,
                    bottom = innerPadding.calculateBottomPadding()
                )
        ) {
            if (shown == null) return@LazyVerticalGrid
            if (shown.isEmpty()) {
                item(span = { GridItemSpan(maxLineSpan) }) { NothingIgnored() }
            }
            itemsIndexed(shown, key = { _, file -> file.fileId }) { index, file ->
                IgnoredOnShelf(
                    file = file,
                    index = index,
                    // El otro de su fila.
                    neighbor = shown.getOrNull(index xor 1).takeIf { columns > 1 },
                    onRestore = {
                        departures.start(file, shown)
                        onRestore(file)
                    },
                    enabled = !departures.isLeaving(file),
                    gone = { departures.progressOf(file) },
                    modifier =
                        Modifier.animateItem(
                            fadeInSpec = tween(MOVE_MILLIS),
                            placementSpec = tween(MOVE_MILLIS),
                            // Ya ha saltado.
                            fadeOutSpec = null
                        )
                )
            }
        }
    }
}

/**
 * @param neighbor el de al lado. Los dos dejan el mismo sitio al texto, para que sus botones
 *   queden a la misma altura.
 * @param gone cuánto ha saltado, de 0 a 1.
 */
@Composable
private fun IgnoredOnShelf(
    file: IgnoredFile,
    index: Int,
    neighbor: IgnoredFile?,
    onRestore: () -> Unit,
    enabled: Boolean,
    gone: () -> Float,
    modifier: Modifier
) {
    val fades = Modifier.graphicsLayer { alpha = 1 - part(gone(), 0f, 0.33f) }
    val restoreLabel = stringResource(R.string.ignored_restore_file, file.fileName)
    Column(modifier.padding(bottom = 24.dp)) {
        Box(
            // Un libro vencido pisa la tabla.
            modifier = Modifier.zIndex(1f).fillMaxWidth().height(158.dp),
            contentAlignment = Alignment.BottomCenter
        ) {
            IgnoredBook(
                reason = file.reason,
                modifier =
                    Modifier
                        .graphicsLayer { if (gone() > 0f) jump(gone(), index) }
                        .fliesFromBefore(file.fileId, index)
            )
        }
        Column(Modifier.appearsAfterBooks()) {
            ShelfBoard()
            Column(fades.padding(start = 6.dp, top = 10.dp, end = 6.dp)) {
                Box(Modifier.padding(bottom = 10.dp)) {
                    FileAndReason(file)
                    if (neighbor != null) {
                        FileAndReason(neighbor, Modifier.alpha(0f).clearAndSetSemantics {})
                    }
                }
                PaperButton(
                    text = stringResource(R.string.ignored_restore),
                    onClick = onRestore,
                    modifier =
                        Modifier.fillMaxWidth().semantics { contentDescription = restoreLabel },
                    isSmall = true,
                    enabled = enabled
                )
            }
        }
    }
}

@Composable
private fun FileAndReason(file: IgnoredFile, modifier: Modifier = Modifier) {
    Column(modifier) {
        Text(
            text = reasonText(file.reason),
            style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 20.sp)
        )
        FileName(file.fileName, Modifier.padding(top = 3.dp))
    }
}

@Composable
private fun reasonText(reason: IgnoreReason) = stringResource(
    when (reason) {
        IgnoreReason.DUPLICATE -> R.string.ignored_duplicate
        IgnoreReason.REPLACED -> R.string.ignored_replaced
        IgnoreReason.REMOVED_FROM_LIBRARY -> R.string.ignored_removed
        IgnoreReason.UNREADABLE -> R.string.ignored_unreadable
    }
)

/** La repisa vacía, con los huecos de los libros que podría haber. */
@Composable
private fun NothingIgnored() {
    val colors = LocalBookColors.current
    Column(
        modifier = Modifier.appearsAfterBooks().fillMaxWidth().padding(top = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(9.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (height in listOf(92.dp, 104.dp, 92.dp)) {
                Spacer(Modifier.size(58.dp, height).emptySpot(colors.onBackgroundSoft, 2.dp))
            }
        }
        ShelfBoard()
        Text(
            text = stringResource(R.string.ignored_empty_title),
            modifier = Modifier.padding(top = 18.dp).semantics { heading() },
            style = WorkTitleStyle.copy(fontSize = 20.sp, lineHeight = 27.sp),
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.ignored_empty),
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            color = colors.onBackgroundSoft,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IgnoredFilesPreview() {
    RaccoonTailTheme {
        BookTheme(palette = null) {
            IgnoredFilesContent(
                files =
                    listOf(
                        IgnoredFile(1, "mh04_es (1).epub", IgnoreReason.DUPLICATE),
                        IgnoredFile(2, "comprado_v1.epub", IgnoreReason.UNREADABLE)
                    ),
                onBack = {},
                onRestore = {}
            )
        }
    }
}
