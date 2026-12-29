package app.raccoontail.ignored

import android.content.res.Configuration
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.ListItem
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.CenteredMessage
import app.raccoontail.ui.components.FileName

/** Archivos ignorados (V19): por qué lo están y cómo devolverlos a la revisión. */
@Composable
fun IgnoredFilesScreen(onBack: () -> Unit, viewModel: IgnoredFilesViewModel = hiltViewModel()) {
    val files by viewModel.files.collectAsStateWithLifecycle()
    IgnoredFilesContent(files, onBack, viewModel::onRestore)
}

@Composable
private fun IgnoredFilesContent(
    files: List<IgnoredFile>?,
    onBack: () -> Unit,
    onRestore: (IgnoredFile) -> Unit
) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.ignored_title), onBack) }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding)) {
            if (files?.isEmpty() == true) {
                item {
                    CenteredMessage(
                        title = stringResource(R.string.ignored_empty_title),
                        message = stringResource(R.string.ignored_empty)
                    )
                }
            }
            items(files.orEmpty(), key = { it.fileId }) { file ->
                val restoreLabel = stringResource(R.string.ignored_restore_file, file.fileName)
                ListItem(
                    supportingContent = { Text(reasonText(file.reason)) },
                    trailingContent = {
                        TextButton(
                            onClick = { onRestore(file) },
                            modifier = Modifier.semantics { contentDescription = restoreLabel }
                        ) {
                            Text(stringResource(R.string.ignored_restore))
                        }
                    }
                ) {
                    FileName(file.fileName)
                }
                HorizontalDivider()
            }
        }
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

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IgnoredFilesPreview() {
    RaccoonTailTheme {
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
