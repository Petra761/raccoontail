package app.raccoontail.review

import android.content.res.Configuration
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.domain.readyBooks
import app.raccoontail.importing.ImportProgress
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.BottomBar
import app.raccoontail.ui.components.NoticeHost

/** Lo que se puede hacer con las cajas de la revisión. */
internal class ReviewActions(
    val onOpenGroup: (fileIds: List<Long>) -> Unit = {},
    val onEdit: (fileIds: List<Long>) -> Unit = {},
    val onIdentify: (fileIds: List<Long>) -> Unit = {},
    val onApprove: (List<PendingBook>) -> Unit = {},
    val onAdd: (ReviewEntry.SameVolume) -> Unit = {},
    val onReplace: (ReviewEntry.SameVolume) -> Unit = {},
    val onUseForMissing: (ReviewEntry.SameVolume) -> Unit = {},
    val onIgnore: (PendingBook) -> Unit = {},
    val onAccept: (ReviewEntry.Suggestion) -> Unit = {},
    val onChoose: (ReviewEntry.Suggestion) -> Unit = {},
    val onDismiss: (ReviewEntry.Suggestion) -> Unit = {}
)

/** Revisión (V11): lo que la app propone para cada libro nuevo, agrupado por serie. */
@Composable
fun ReviewScreen(
    viewModel: ReviewViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onOpenGroup: (fileIds: List<Long>) -> Unit,
    onEdit: (fileIds: List<Long>) -> Unit,
    onIdentify: (fileIds: List<Long>) -> Unit,
    onIdentifySeries: (seriesId: Long) -> Unit
) {
    val boxes = viewModel.boxes
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    LaunchedEffect(entries) { entries?.let(boxes::update) }
    DisposableEffect(boxes) { onDispose { boxes.settle() } }
    val progress by viewModel.importProgress.collectAsStateWithLifecycle()
    val replacing by viewModel.replacing.collectAsStateWithLifecycle()
    val isLookingUp by viewModel.isLookingUp.collectAsStateWithLifecycle()
    var toReplace by remember { mutableStateOf<ReviewEntry.SameVolume?>(null) }

    ReviewContent(
        boxes = boxes,
        progress = progress,
        replacing = replacing,
        isLookingUp = isLookingUp,
        snackbar = snackbar,
        onBack = onBack,
        actions =
            ReviewActions(
                onOpenGroup = onOpenGroup,
                onEdit = onEdit,
                onIdentify = onIdentify,
                onApprove = viewModel::approve,
                onAdd = viewModel::addToVolume,
                onReplace = { toReplace = it },
                onUseForMissing = viewModel::useForMissing,
                onIgnore = viewModel::ignore,
                onAccept = viewModel::acceptSuggestion,
                onChoose = { onIdentifySeries(it.seriesId) },
                onDismiss = viewModel::dismissSuggestion
            )
    )

    toReplace?.let { entry ->
        ReplaceDialog(
            entry = entry,
            onConfirm = {
                toReplace = null
                viewModel.replace(entry)
            },
            onDismiss = { toReplace = null }
        )
    }
}

@Composable
internal fun ReviewContent(
    boxes: ReviewBoxes,
    progress: ImportProgress?,
    replacing: Boolean,
    isLookingUp: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    actions: ReviewActions
) = BookTheme(palette = null) {
    val shown = boxes.shown
    // Desde aquí y no en cada caja: las que no se ven también tienen que terminar de irse.
    for (box in shown.orEmpty()) {
        val motion = box.motion ?: continue
        key(box.id) {
            LaunchedEffect(motion) {
                motion.run()
                boxes.finish(box)
            }
        }
    }
    val listState = rememberLazyListState()
    val isScrolled by remember { derivedStateOf { listState.canScrollBackward } }
    Scaffold(
        containerColor = LocalBookColors.current.background,
        contentColor = LocalBookColors.current.onBackground,
        topBar = { BackTopBar(stringResource(R.string.review_title), onBack, isScrolled) },
        bottomBar = { ApproveReady(shown.orEmpty(), actions.onApprove) },
        snackbarHost = { NoticeHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(top = innerPadding.calculateTopPadding()),
            state = listState,
            contentPadding = innerPadding.withoutTop(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (progress != null) {
                item(key = "leyendo") { ReadingNewBooks(progress) }
            } else if (shown?.isEmpty() == true) {
                item(key = "nada") { AllReviewed() }
            }
            items(shown.orEmpty(), key = { it.id }) { box ->
                Box(
                    Modifier
                        .widthIn(max = WidestBox)
                        .shrinksWith(box)
                        .padding(start = 18.dp, top = 8.dp, end = 18.dp, bottom = 26.dp)
                ) {
                    EntryCard(box, replacing, isLookingUp, actions)
                }
            }
        }
    }
}

/** En horizontal o en una tableta, una caja más ancha ya no parecería una caja. */
private val WidestBox = 480.dp

private fun PaddingValues.withoutTop() = PaddingValues(bottom = calculateBottomPadding())

@Composable
private fun EntryCard(
    box: ReviewBox,
    replacing: Boolean,
    isLookingUp: Boolean,
    actions: ReviewActions
) {
    when (val entry = box.entry) {
        is ReviewEntry.SeriesGroup ->
            GroupCard(
                group = entry,
                box = box,
                onOpen = { actions.onOpenGroup(entry.books.map { it.fileId }) },
                isLookingUp = isLookingUp,
                onIdentify = { actions.onIdentify(entry.books.map { it.fileId }) },
                onApprove = { actions.onApprove(entry.approvable) }
            )

        is ReviewEntry.Suggestion ->
            SuggestionCard(
                entry = entry,
                box = box,
                onDismiss = { actions.onDismiss(entry) },
                onAccept = { actions.onAccept(entry) },
                onChoose = { actions.onChoose(entry) }
            )

        is ReviewEntry.SameVolume -> {
            val onEdit = { actions.onEdit(listOf(entry.book.fileId)) }
            if (entry.isMissing) {
                MissingVolumeCard(
                    entry = entry,
                    box = box,
                    enabled = !replacing,
                    onEdit = onEdit,
                    onUse = { actions.onUseForMissing(entry) }
                )
            } else {
                SameVolumeCard(
                    entry = entry,
                    box = box,
                    enabled = !replacing,
                    onEdit = onEdit,
                    onAdd = { actions.onAdd(entry) },
                    onReplace = { actions.onReplace(entry) }
                )
            }
        }

        is ReviewEntry.ExactCopy ->
            CopyCard(entry, box, onIgnore = { actions.onIgnore(entry.book) })

        is ReviewEntry.Unreadable ->
            UnreadableCard(entry, box, onIgnore = { actions.onIgnore(entry.book) })
    }
}

/** Todo lo que no tiene dudas, de una vez. */
@Composable
private fun ApproveReady(boxes: List<ReviewBox>, onApprove: (List<PendingBook>) -> Unit) {
    val ready = boxes.filter { it.canBeTouched }.map { it.entry }.readyBooks
    if (ready.isEmpty()) return
    BottomBar {
        ObiButton(
            text = pluralStringResource(R.plurals.review_approve_ready, ready.size, ready.size),
            onClick = { onApprove(ready) }
        )
    }
}

/** Los lomos que caben en la repisa mientras se leen libros. */
private const val MOST_SPINES = 40
private val SpineColors =
    listOf(0x3A68A4, 0x23756D, 0x8A6415, 0xB8436A, 0x69499A, 0xA8512F).map(::rgb)

/** Los libros van apareciendo debajo a medida que se leen, y la repisa se va llenando. */
@Composable
private fun ReadingNewBooks(progress: ImportProgress) {
    val empty = LocalBookColors.current.paperStrong
    val spines = progress.total.coerceIn(1, MOST_SPINES)
    val read = spines * progress.done / progress.total.coerceAtLeast(1)
    Column(Modifier.padding(start = 18.dp, top = 4.dp, end = 18.dp, bottom = 18.dp)) {
        Text(
            text = stringResource(R.string.review_reading, progress.done, progress.total),
            modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
            color = LocalBookColors.current.onBackgroundSoft
        )
        Spacer(
            Modifier
                .padding(start = 4.dp, top = 8.dp, end = 4.dp)
                .fillMaxWidth()
                .height(30.dp)
                .drawBehind {
                    val gap = 2.dp.toPx()
                    val width = (size.width + gap) / MOST_SPINES - gap
                    repeat(spines) { index ->
                        val height = SpineHeights[index % SpineHeights.size].dp.toPx()
                        drawRect(
                            color = if (index < read) SpineColors[index * 5 % 6] else empty,
                            topLeft = Offset(index * (width + gap), size.height - height),
                            size = Size(width, height)
                        )
                    }
                }
        )
        ShelfBoard()
    }
}

private val SpineHeights = listOf(23, 26, 30, 26, 23, 30, 26, 26, 30)

@Composable
private fun AllReviewed() {
    val colors = LocalBookColors.current
    Column(
        modifier = Modifier.widthIn(max = WidestBox).padding(horizontal = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        BookBox(
            books = {},
            modifier = Modifier.graphicsLayer {
                scaleX = 0.8f
                scaleY = 0.8f
            }
        ) {
            val color = LocalBookColors.current.main
            Spacer(
                Modifier
                    .align(Alignment.CenterHorizontally)
                    .padding(vertical = 16.dp)
                    .size(width = 74.dp, height = 46.dp)
                    .drawBehind { drawCheck(color) }
            )
        }
        Text(
            text = stringResource(R.string.review_empty_title),
            modifier = Modifier.padding(top = 14.dp).semantics { heading() },
            style = WorkTitleStyle.copy(fontSize = 20.sp, lineHeight = 28.sp),
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.review_empty),
            modifier = Modifier.padding(top = 4.dp, bottom = 24.dp),
            color = colors.onBackgroundSoft,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
    }
}

private fun DrawScope.drawCheck(color: Color) {
    val check =
        Path().apply {
            moveTo(size.width * 0.2f, size.height * 0.52f)
            lineTo(size.width * 0.41f, size.height * 0.82f)
            lineTo(size.width * 0.8f, size.height * 0.2f)
        }
    val line = Stroke(8.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)
    drawPath(check, color, style = line)
}

private class PreviewEntries : PreviewParameterProvider<List<ReviewEntry>> {
    override val values =
        sequenceOf(
            listOf(
                ReviewEntry.SeriesGroup(
                    title = "Make Heroine ga Oosugiru!",
                    seriesId = null,
                    books = listOf(book(1, 1.0), book(2, 2.0), book(3, 3.0), book(4, null, true))
                ),
                ReviewEntry.SameVolume(
                    book = book(5, 4.0),
                    seriesTitle = "Make Heroine ga Oosugiru!",
                    volume = ShelfVolume(1, 4.0, emptyList()),
                    current = ShelfFile(9, "", "mh04_es.epub", "es", false, 0.6, null, 3)
                ),
                ReviewEntry.SeriesGroup(
                    title = "otaku_ln_v3",
                    seriesId = null,
                    books = listOf(book(10, 3.0).copy(title = "otaku_ln_v3", optionCount = 3))
                ),
                ReviewEntry.SeriesGroup(
                    title = "x91k",
                    seriesId = null,
                    books = listOf(book(11, 1.0).copy(lookup = LookupState.WAITING))
                ),
                ReviewEntry.Suggestion(1, "Losing Heroines", "Make Heroine ga Oosugiru!", 1),
                ReviewEntry.ExactCopy(book(6, 1.0), originalName = "m4k3ine001.epub"),
                ReviewEntry.Unreadable(book(7, null), UnreadableReason.DRM),
                ReviewEntry.Unreadable(book(8, null), UnreadableReason.DAMAGED)
            ),
            emptyList()
        )

    private fun book(id: Long, volumeNumber: Double?, needsCheck: Boolean = false) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "m4k3ine00$id.epub",
        title = "Make Heroine ga Oosugiru!",
        volumeNumber = volumeNumber,
        kind = SeriesKind.LIGHT_NOVEL,
        language = "es",
        needsCheck = needsCheck
    )
}

@Preview(name = "Claro", locale = "es", heightDp = 1700)
@Preview(
    name = "Oscuro",
    locale = "es",
    heightDp = 1700,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Composable
private fun ReviewPreview(@PreviewParameter(PreviewEntries::class) entries: List<ReviewEntry>) {
    RaccoonTailTheme {
        ReviewContent(
            boxes = remember { ReviewBoxes().apply { update(entries) } },
            progress = null,
            replacing = false,
            isLookingUp = false,
            snackbar = remember { SnackbarHostState() },
            onBack = {},
            actions = ReviewActions()
        )
    }
}
