package app.raccoontail.review

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.components.SmallCoverWidth
import app.raccoontail.ui.volumeName

/**
 * Grupo en revisión (V12): cada archivo con su tomo, para comprobarlos antes de aprobar.
 * Tocar uno lo abre; el lápiz lo corrige.
 */
@Composable
fun ReviewGroupScreen(
    fileIds: List<Long>,
    viewModel: ReviewViewModel,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    onEdit: (fileIds: List<Long>) -> Unit,
    onIdentify: (fileIds: List<Long>) -> Unit
) {
    val entries by viewModel.entries.collectAsStateWithLifecycle()
    val group = entries?.groupOf(fileIds)

    // No queda nada que revisar aquí: se aprobó todo.
    val finished = entries != null && group == null
    LaunchedEffect(finished) { if (finished) onBack() }

    ReviewGroupContent(
        group = group,
        snackbar = snackbar,
        onBack = onBack,
        onBookClick = onBookClick,
        onEdit = onEdit,
        onIdentify = onIdentify,
        onApprove = viewModel::approve
    )
}

@Composable
private fun ReviewGroupContent(
    group: ReviewEntry.SeriesGroup?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    onEdit: (fileIds: List<Long>) -> Unit,
    onIdentify: (fileIds: List<Long>) -> Unit,
    onApprove: (List<PendingBook>) -> Unit
) {
    Scaffold(
        topBar = { BackTopBar(group?.title.orEmpty(), onBack) },
        bottomBar = {
            if (group != null) {
                GroupButtons(
                    approvableCount = group.approvable.size,
                    onIdentify = { onIdentify(group.books.map { it.fileId }) },
                    onApprove = { onApprove(group.approvable) }
                )
            }
        },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding)) {
            if (group == null) return@LazyColumn
            group.books.firstNotNullOfOrNull { it.secondTitle }?.let { secondTitle ->
                item {
                    Text(
                        text = secondTitle,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 8.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            items(group.books, key = { it.fileId }) { book ->
                BookRow(
                    book = book,
                    isRepeated = group.isRepeated(book),
                    onClick = { onBookClick(book.uri) },
                    onEdit = { onEdit(listOf(book.fileId)) }
                )
                HorizontalDivider()
            }
        }
    }
}

@Composable
private fun BookRow(
    book: PendingBook,
    isRepeated: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(
                    onClickLabel = stringResource(R.string.review_open_book),
                    onClick = onClick
                ).padding(start = 16.dp, top = 8.dp, bottom = 8.dp, end = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(book.coverPath, Modifier.width(SmallCoverWidth))
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            val volume = volumeName(book.volumeNumber, stringResource(R.string.volume_unknown))
            Text(
                text =
                    if (book.needsCheck) {
                        stringResource(R.string.review_check_volume, volume)
                    } else {
                        volume
                    },
                style = MaterialTheme.typography.titleMedium,
                color =
                    if (book.needsCheck) {
                        MaterialTheme.colorScheme.tertiary
                    } else {
                        MaterialTheme.colorScheme.onSurface
                    }
            )
            FileName(book.fileName)
            if (isRepeated) {
                Text(
                    text = stringResource(R.string.review_repeated),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        IconButton(onClick = onEdit) {
            Icon(
                painter = painterResource(R.drawable.ic_edit),
                contentDescription = stringResource(R.string.review_edit, book.fileName)
            )
        }
    }
}

@Composable
private fun GroupButtons(approvableCount: Int, onIdentify: () -> Unit, onApprove: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        OutlinedButton(onClick = onIdentify, modifier = Modifier.weight(1f)) {
            Text(stringResource(R.string.review_identify))
        }
        // Lo dudoso no se aprueba con el grupo: hay que corregirlo o confirmarlo.
        Button(
            onClick = onApprove,
            modifier = Modifier.weight(1f),
            enabled = approvableCount > 0
        ) {
            Text(stringResource(R.string.review_approve_some, approvableCount))
        }
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReviewGroupPreview() {
    fun book(id: Long, volumeNumber: Double?) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "m4k3ine00$id.epub",
        title = "Make Heroine ga Oosugiru!",
        volumeNumber = volumeNumber,
        kind = SeriesKind.LIGHT_NOVEL,
        needsCheck = volumeNumber == null
    )
    RaccoonTailTheme {
        ReviewGroupContent(
            group =
                ReviewEntry.SeriesGroup(
                    title = "Make Heroine ga Oosugiru!",
                    seriesId = null,
                    books = listOf(book(1, 1.0), book(2, 2.0), book(3, 2.0), book(4, null))
                ),
            snackbar = remember { SnackbarHostState() },
            onBack = {},
            onBookClick = {},
            onEdit = {},
            onIdentify = {},
            onApprove = {}
        )
    }
}
