package app.raccoontail.settings

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.ui.components.BackTopBar

/** Ajustes (V17). Cada opción llega con la función que la usa. */
@Composable
fun SettingsScreen(
    onBack: () -> Unit,
    onFoldersClick: () -> Unit,
    onIgnoredClick: () -> Unit,
    viewModel: SettingsViewModel = hiltViewModel()
) {
    val folderCount by viewModel.folderCount.collectAsStateWithLifecycle()
    val ignoredCount by viewModel.ignoredCount.collectAsStateWithLifecycle()
    val search by viewModel.search.collectAsStateWithLifecycle()
    SettingsContent(
        folderCount = folderCount,
        ignoredCount = ignoredCount,
        search = search,
        onBack = onBack,
        onFoldersClick = onFoldersClick,
        onIgnoredClick = onIgnoredClick,
        onSearchNow = viewModel::onSearchNow
    )
}

@Composable
private fun SettingsContent(
    folderCount: Int?,
    ignoredCount: Int?,
    search: SearchStatus,
    onBack: () -> Unit,
    onFoldersClick: () -> Unit,
    onIgnoredClick: () -> Unit,
    onSearchNow: () -> Unit
) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.settings_title), onBack) }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding)) {
            item {
                Text(
                    text = stringResource(R.string.settings_library),
                    modifier =
                        Modifier
                            .padding(horizontal = 16.dp, vertical = 8.dp)
                            .semantics { heading() },
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            item { FoldersRow(folderCount, onFoldersClick) }
            // Sin carpetas no hay dónde buscar.
            if (folderCount != null && folderCount > 0) {
                item { SearchNowRow(search, onSearchNow) }
            }
            item { IgnoredRow(ignoredCount, onIgnoredClick) }
        }
    }
}

@Composable
private fun FoldersRow(folderCount: Int?, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = {
            if (folderCount != null) {
                Text(
                    if (folderCount == 0) {
                        stringResource(R.string.settings_no_folders)
                    } else {
                        pluralStringResource(
                            R.plurals.settings_folder_count,
                            folderCount,
                            folderCount
                        )
                    }
                )
            }
        },
        trailingContent = {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    ) {
        Text(stringResource(R.string.folders_title))
    }
}

@Composable
private fun IgnoredRow(count: Int?, onClick: () -> Unit) {
    ListItem(
        modifier = Modifier.clickable(onClick = onClick),
        supportingContent = {
            if (count != null) {
                Text(
                    if (count == 0) {
                        stringResource(R.string.settings_no_ignored)
                    } else {
                        pluralStringResource(R.plurals.settings_ignored_count, count, count)
                    }
                )
            }
        },
        trailingContent = {
            Icon(painterResource(R.drawable.ic_chevron_right), contentDescription = null)
        }
    ) {
        Text(stringResource(R.string.ignored_title))
    }
}

@Composable
private fun SearchNowRow(search: SearchStatus, onClick: () -> Unit) {
    val searching = search == SearchStatus.Searching
    val status =
        when (search) {
            SearchStatus.NotStarted -> null

            SearchStatus.Searching -> stringResource(R.string.settings_searching)

            SearchStatus.Failed -> stringResource(R.string.settings_search_failed)

            is SearchStatus.Finished ->
                if (search.newBookCount == 0) {
                    stringResource(R.string.settings_nothing_new)
                } else {
                    pluralStringResource(
                        R.plurals.settings_new_books,
                        search.newBookCount,
                        search.newBookCount
                    )
                }
        }
    ListItem(
        modifier = Modifier.clickable(enabled = !searching, onClick = onClick),
        supportingContent =
            status?.let {
                {
                    // liveRegion: TalkBack lee el resultado en cuanto aparece.
                    Text(it, Modifier.semantics { liveRegion = LiveRegionMode.Polite })
                }
            },
        trailingContent = {
            if (searching) {
                CircularProgressIndicator(Modifier.size(24.dp), strokeWidth = 2.dp)
            } else {
                Icon(painterResource(R.drawable.ic_refresh), contentDescription = null)
            }
        }
    ) {
        Text(stringResource(R.string.settings_search_now))
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SettingsPreview() {
    RaccoonTailTheme {
        SettingsContent(
            folderCount = 2,
            ignoredCount = 1,
            search = SearchStatus.Finished(newBookCount = 3),
            onBack = {},
            onFoldersClick = {},
            onIgnoredClick = {},
            onSearchNow = {}
        )
    }
}
