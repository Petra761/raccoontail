package app.raccoontail.review

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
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
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.domain.readyBooks
import app.raccoontail.importing.ImportProgress
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.CenteredMessage

/** Lo que se puede hacer con las tarjetas de la revisión. */
private class ReviewActions(
    val onOpenGroup: (fileIds: List<Long>) -> Unit = {},
    val onEdit: (fileIds: List<Long>) -> Unit = {},
    val onIdentify: (fileIds: List<Long>) -> Unit = {},
    val onApprove: (List<PendingBook>) -> Unit = {},
    val onAdd: (ReviewEntry.SameVolume) -> Unit = {},
    val onReplace: (ReviewEntry.SameVolume) -> Unit = {},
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
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val progress by viewModel.importProgress.collectAsStateWithLifecycle()
    val replacing by viewModel.replacing.collectAsStateWithLifecycle()
    val isLookingUp by viewModel.isLookingUp.collectAsStateWithLifecycle()
    var toReplace by remember { mutableStateOf<ReviewEntry.SameVolume?>(null) }

    ReviewContent(
        entries = entries,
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
                onIgnore = viewModel::ignore,
                onAccept = { suggestion ->
                    val entryId = suggestion.entryId
                    val title = suggestion.workTitle
                    if (entryId != null && title != null) {
                        viewModel.identifySeries(suggestion.seriesId, entryId, title)
                    }
                },
                onChoose = { onIdentifySeries(it.seriesId) },
                onDismiss = { viewModel.dismissSuggestion(it.seriesId) }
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
private fun ReviewContent(
    entries: List<ReviewEntry>?,
    progress: ImportProgress?,
    replacing: Boolean,
    isLookingUp: Boolean,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    actions: ReviewActions
) {
    Scaffold(
        topBar = {
            BackTopBar(stringResource(R.string.review_title), onBack) {
                val ready = entries.orEmpty().readyBooks
                if (ready.isNotEmpty()) {
                    Button(
                        onClick = { actions.onApprove(ready) },
                        modifier = Modifier.padding(end = 16.dp)
                    ) {
                        Text(
                            pluralStringResource(
                                R.plurals.review_approve_ready,
                                ready.size,
                                ready.size
                            )
                        )
                    }
                }
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            if (progress != null) {
                item { ReadingNewBooks(progress) }
            } else if (entries?.isEmpty() == true) {
                item { AllReviewed() }
            }
            items(entries.orEmpty(), key = { it.key }) { entry ->
                when (entry) {
                    is ReviewEntry.SeriesGroup ->
                        GroupCard(
                            group = entry,
                            onOpen = { actions.onOpenGroup(entry.books.map { it.fileId }) },
                            isLookingUp = isLookingUp,
                            onIdentify = { actions.onIdentify(entry.books.map { it.fileId }) },
                            onApprove = { actions.onApprove(entry.approvable) }
                        )

                    is ReviewEntry.Suggestion ->
                        SuggestionCard(
                            entry = entry,
                            onDismiss = { actions.onDismiss(entry) },
                            onAccept = { actions.onAccept(entry) },
                            onChoose = { actions.onChoose(entry) }
                        )

                    is ReviewEntry.SameVolume ->
                        SameVolumeCard(
                            entry = entry,
                            enabled = !replacing,
                            onEdit = { actions.onEdit(listOf(entry.book.fileId)) },
                            onAdd = { actions.onAdd(entry) },
                            onReplace = { actions.onReplace(entry) }
                        )

                    is ReviewEntry.ExactCopy ->
                        CopyCard(entry, onIgnore = { actions.onIgnore(entry.book) })

                    is ReviewEntry.Unreadable ->
                        UnreadableCard(entry, onIgnore = { actions.onIgnore(entry.book) })
                }
            }
        }
    }
}

/** Distingue cada tarjeta aunque la lista cambie de orden. */
private val ReviewEntry.key: String
    get() =
        when (this) {
            is ReviewEntry.SeriesGroup -> "group-${books.first().fileId}"
            is ReviewEntry.SameVolume -> "file-${book.fileId}"
            is ReviewEntry.Suggestion -> "series-$seriesId"
            is ReviewEntry.ExactCopy -> "file-${book.fileId}"
            is ReviewEntry.Unreadable -> "file-${book.fileId}"
        }

/** Los libros van apareciendo debajo a medida que se leen. */
@Composable
private fun ReadingNewBooks(progress: ImportProgress) {
    Text(
        text = stringResource(R.string.review_reading, progress.done, progress.total),
        modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun AllReviewed() {
    CenteredMessage(
        title = stringResource(R.string.review_empty_title),
        message = stringResource(R.string.review_empty),
        image = {
            Icon(
                painter = painterResource(R.drawable.ic_check_circle),
                contentDescription = null,
                modifier = Modifier.size(48.dp),
                tint = MaterialTheme.colorScheme.primary
            )
        }
    )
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
                    volumeId = 1,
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
            entries = entries,
            progress = null,
            replacing = false,
            isLookingUp = false,
            snackbar = remember { SnackbarHostState() },
            onBack = {},
            actions = ReviewActions()
        )
    }
}
