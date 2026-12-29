package app.raccoontail.folders

import android.content.res.Configuration
import android.text.format.DateUtils
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.ui.components.BackTopBar
import kotlin.time.Clock
import kotlin.time.Instant

/** Carpetas (V18): las que se vigilan, con su estado. */
@Composable
fun FoldersScreen(onBack: () -> Unit, viewModel: FoldersViewModel = hiltViewModel()) {
    val folders by viewModel.folders.collectAsStateWithLifecycle()
    val result by viewModel.result.collectAsStateWithLifecycle()
    val snackbar = remember { SnackbarHostState() }
    FolderResultMessage(result, snackbar, onShown = viewModel::onResultShown)

    // Se guarda aparte porque Android puede cerrar la app mientras se elige la carpeta.
    var folderToReplace by rememberSaveable { mutableStateOf<Long?>(null) }
    val pickFolder = rememberFolderPicker(viewModel::onFolderPicked)
    val pickFolderAgain =
        rememberFolderPicker { treeUri ->
            folderToReplace?.let { viewModel.onFolderPickedAgain(it, treeUri) }
        }

    FoldersContent(
        folders = folders,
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

@Composable
private fun FoldersContent(
    folders: List<WatchedFolder>?,
    snackbar: SnackbarHostState,
    onBack: () -> Unit,
    onAdd: () -> Unit,
    onChooseAgain: (WatchedFolder) -> Unit,
    onRemove: (WatchedFolder) -> Unit
) {
    var folderToRemove by remember { mutableStateOf<WatchedFolder?>(null) }

    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.folders_title), onBack) },
        snackbarHost = { SnackbarHost(snackbar) }
    ) { innerPadding ->
        LazyColumn(
            modifier = Modifier.fillMaxSize().padding(innerPadding),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            // Todavía no se sabe qué carpetas hay: no se muestra nada.
            if (folders == null) return@LazyColumn
            items(folders, key = { it.id }) { folder ->
                FolderCard(
                    folder = folder,
                    onChooseAgain = { onChooseAgain(folder) },
                    onRemove = { folderToRemove = folder }
                )
            }
            item {
                OutlinedButton(onClick = onAdd, modifier = Modifier.fillMaxWidth()) {
                    Icon(painterResource(R.drawable.ic_add), contentDescription = null)
                    Text(
                        text = stringResource(R.string.folders_add),
                        modifier = Modifier.padding(start = 8.dp)
                    )
                }
            }
            item {
                Text(
                    text = stringResource(R.string.folders_help),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
    }

    folderToRemove?.let { folder ->
        RemoveFolderDialog(
            folderName = folder.name,
            onConfirm = {
                folderToRemove = null
                onRemove(folder)
            },
            onDismiss = { folderToRemove = null }
        )
    }
}

@Composable
private fun FolderCard(folder: WatchedFolder, onChooseAgain: () -> Unit, onRemove: () -> Unit) {
    val noAccessBorder = BorderStroke(1.dp, MaterialTheme.colorScheme.error)
    Card(
        modifier = Modifier.fillMaxWidth(),
        colors =
            CardDefaults.cardColors(
                containerColor = MaterialTheme.colorScheme.surfaceContainer,
                contentColor = MaterialTheme.colorScheme.onSurface
            ),
        border = if (folder.hasAccess) null else noAccessBorder
    ) {
        Row(verticalAlignment = Alignment.Top) {
            Icon(
                painter = painterResource(R.drawable.ic_folder),
                contentDescription = null,
                modifier = Modifier.padding(start = 16.dp, top = 16.dp)
            )
            Column(
                modifier = Modifier.weight(1f).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(4.dp)
            ) {
                Text(folder.name, style = MaterialTheme.typography.titleMedium)
                val path = remember(folder.treeUri) { folderPath(folder.treeUri) }
                // La ruta solo ayuda si dice algo más que el nombre.
                if (path != null && path != folder.name) {
                    Text(
                        text = path,
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (folder.hasAccess) {
                    Text(
                        text = folderStatus(folder),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                } else {
                    Text(
                        text = stringResource(R.string.folders_no_access),
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                    OutlinedButton(onClick = onChooseAgain) {
                        Text(stringResource(R.string.folders_choose_again))
                    }
                }
            }
            FolderMenu(folder.name, onRemove)
        }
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
private fun FolderMenu(folderName: String, onRemove: () -> Unit) {
    var expanded by remember { mutableStateOf(false) }
    Box {
        IconButton(onClick = { expanded = true }) {
            Icon(
                painter = painterResource(R.drawable.ic_more_vert),
                contentDescription = stringResource(R.string.folders_options, folderName)
            )
        }
        DropdownMenu(expanded = expanded, onDismissRequest = { expanded = false }) {
            DropdownMenuItem(
                text = { Text(stringResource(R.string.folders_remove)) },
                onClick = {
                    expanded = false
                    onRemove()
                }
            )
        }
    }
}

/** Quitar carpeta (V31): dice qué pasa con los libros antes de hacerlo. */
@Composable
private fun RemoveFolderDialog(folderName: String, onConfirm: () -> Unit, onDismiss: () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(stringResource(R.string.folders_remove_title, folderName)) },
        text = { Text(stringResource(R.string.folders_remove_message)) },
        confirmButton = {
            TextButton(onClick = onConfirm) { Text(stringResource(R.string.folders_remove)) }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.action_cancel)) }
        }
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun FoldersPreview() {
    val storage = "content://com.android.externalstorage.documents/tree/primary%3A"
    RaccoonTailTheme {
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
