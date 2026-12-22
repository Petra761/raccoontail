package app.raccoontail.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.raccoontail.data.book.TocEntry

/** Índice (V22). Los marcadores llegan en la sesión 9. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
internal fun TableOfContentsScreen(
    title: String,
    entries: List<TocEntry>,
    currentIndex: Int?,
    onEntryClick: (TocEntry) -> Unit,
    onClose: () -> Unit
) {
    Scaffold(
        topBar = {
            TopAppBar(
                title = { Text(text = title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = {
                    IconButton(onClick = onClose) {
                        Icon(
                            painter = painterResource(R.drawable.reader_ic_close),
                            contentDescription = stringResource(R.string.reader_toc_close)
                        )
                    }
                }
            )
        }
    ) { innerPadding ->
        if (entries.isEmpty()) {
            Box(
                modifier = Modifier.fillMaxSize().padding(innerPadding).padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = stringResource(R.string.reader_toc_empty),
                    textAlign = TextAlign.Center
                )
            }
            return@Scaffold
        }

        // Se abre con el capítulo actual ya a la vista.
        val listState = rememberLazyListState(initialFirstVisibleItemIndex = currentIndex ?: 0)
        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            state = listState,
            contentPadding = innerPadding
        ) {
            itemsIndexed(entries) { index, entry ->
                TocRow(
                    entry = entry,
                    isCurrent = index == currentIndex,
                    onClick = { onEntryClick(entry) }
                )
            }
        }
    }
}

@Composable
private fun TocRow(entry: TocEntry, isCurrent: Boolean, onClick: () -> Unit) {
    Text(
        text =
            if (isCurrent) {
                stringResource(R.string.reader_toc_current, entry.title)
            } else {
                entry.title
            },
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(onClick = onClick)
                .heightIn(min = 48.dp)
                // Cada nivel entra un poco más, para distinguir los subcapítulos.
                .padding(start = 16.dp + 16.dp * entry.level, end = 16.dp)
                .padding(vertical = 8.dp)
                .wrapContentHeight(Alignment.CenterVertically),
        style = MaterialTheme.typography.bodyLarge,
        fontWeight = if (isCurrent) FontWeight.Bold else null
    )
}
