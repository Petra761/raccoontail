package app.raccoontail.folders

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.res.stringResource
import app.raccoontail.R

/**
 * Prepara el selector de carpetas de Android. Devuelve la función que lo abre;
 * [onFolderPicked] recibe la dirección de la carpeta elegida.
 */
@Composable
fun rememberFolderPicker(onFolderPicked: (treeUri: String) -> Unit): () -> Unit {
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocumentTree()) { uri ->
            // Es null si se cerró el selector sin elegir nada.
            if (uri != null) onFolderPicked(uri.toString())
        }
    return { launcher.launch(null) }
}

/** Explica en [snackbar] por qué no se agregó la carpeta. Si se agregó, ya se ve. */
@Composable
fun FolderResultMessage(
    result: AddFolderResult?,
    snackbar: SnackbarHostState,
    onShown: () -> Unit
) {
    val message =
        when (result) {
            is AddFolderResult.AlreadyIncluded ->
                stringResource(R.string.folders_already_included, result.folderName)

            is AddFolderResult.NoPermission -> stringResource(R.string.folders_no_permission)

            is AddFolderResult.Added, null -> null
        }
    LaunchedEffect(result) {
        if (message != null) snackbar.showSnackbar(message)
        if (result != null) onShown()
    }
}
