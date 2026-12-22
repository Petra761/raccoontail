package app.raccoontail.review

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.tooling.preview.PreviewParameter
import androidx.compose.ui.tooling.preview.PreviewParameterProvider
import androidx.compose.ui.unit.dp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.folders.NewFile
import app.raccoontail.ui.components.BackTopBar
import app.raccoontail.ui.components.CenteredMessage
import app.raccoontail.ui.theme.RaccoonTailTheme

/**
 * Revisión (V11). Por ahora es la lista de los EPUB encontrados: tocar uno lo abre. Las
 * propuestas de serie y tomo llegan con la importación.
 */
@Composable
fun ReviewScreen(
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit,
    viewModel: ReviewViewModel = hiltViewModel()
) {
    val newFiles by viewModel.newFiles.collectAsStateWithLifecycle()
    ReviewContent(newFiles, onBack, onBookClick)
}

@Composable
private fun ReviewContent(
    newFiles: List<NewFile>?,
    onBack: () -> Unit,
    onBookClick: (bookUri: String) -> Unit
) {
    Scaffold(
        topBar = { BackTopBar(stringResource(R.string.review_title), onBack) }
    ) { innerPadding ->
        LazyColumn(Modifier.fillMaxSize().padding(innerPadding)) {
            if (newFiles?.isEmpty() == true) item { AllReviewed() }
            items(newFiles.orEmpty(), key = { it.uri }) { file ->
                ListItem(
                    modifier = Modifier.clickable { onBookClick(file.uri) },
                    supportingContent = { Text(file.location) }
                ) {
                    Text(file.name)
                }
                HorizontalDivider()
            }
        }
    }
}

/** Carpeta donde está el archivo, empezando por la que eligió el usuario. */
private val NewFile.location: String
    get() = "$folderName/$relativePath".substringBeforeLast('/')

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

private class PreviewFiles : PreviewParameterProvider<List<NewFile>> {
    override val values =
        sequenceOf(
            listOf(
                NewFile("1", "m4k3ine001.epub", "Libros", "Makeine/m4k3ine001.epub"),
                NewFile("2", "otaku_ln_v3.epub", "Libros", "otaku_ln_v3.epub")
            ),
            emptyList()
        )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun ReviewPreview(@PreviewParameter(PreviewFiles::class) files: List<NewFile>) {
    RaccoonTailTheme { ReviewContent(newFiles = files, onBack = {}, onBookClick = {}) }
}
