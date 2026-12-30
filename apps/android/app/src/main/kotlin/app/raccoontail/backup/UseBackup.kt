package app.raccoontail.backup

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts.CreateDocument
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.ButtonRow
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperCheck
import app.raccoontail.design.PaperDialog
import app.raccoontail.design.ShelfBoard
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.MergeSummary
import app.raccoontail.ui.components.fullTime
import java.time.LocalDate

private const val ZIP = "application/zip"

/** Algunas apps de archivos no saben que un .zip lo es, y le ponen otro tipo. */
private val ZipTypes =
    arrayOf(ZIP, "application/x-zip", "application/x-zip-compressed", "application/octet-stream")

/** "raccoontail-2026-12-29.zip" */
internal fun backupFileName(date: LocalDate) = "raccoontail-$date.zip"

/** Prepara "Guardar como". Devuelve la función que lo abre. */
@Composable
internal fun rememberBackupSaver(onPlaceChosen: (uri: String) -> Unit): () -> Unit {
    val launcher =
        rememberLauncherForActivityResult(CreateDocument(ZIP)) { uri ->
            // Es null si se cerró sin elegir dónde.
            if (uri != null) onPlaceChosen(uri.toString())
        }
    return { launcher.launch(backupFileName(LocalDate.now())) }
}

/** Prepara el selector de archivos para elegir un respaldo. Devuelve la función que lo abre. */
@Composable
fun rememberBackupPicker(onPicked: (uri: String) -> Unit): () -> Unit {
    val launcher =
        rememberLauncherForActivityResult(OpenDocument()) { uri ->
            if (uri != null) onPicked(uri.toString())
        }
    return { launcher.launch(ZipTypes) }
}

/** Cuenta en [snackbar] cómo acabó. Un respaldo guardado ya se ve en la maleta. */
@Composable
fun BackupResultMessage(result: BackupResult?, snackbar: SnackbarHostState, onShown: () -> Unit) {
    val message =
        when (result) {
            BackupResult.SAVED -> stringResource(R.string.backup_saved)
            BackupResult.NOT_SAVED -> stringResource(R.string.backup_not_saved)
            BackupResult.ADDED -> stringResource(R.string.backup_added)
            BackupResult.NOT_ADDED -> stringResource(R.string.backup_not_added)
            null -> null
        }
    LaunchedEffect(result) {
        if (message != null) snackbar.showSnackbar(message)
        if (result != null) onShown()
    }
}

/** Lo que se pregunta o se explica del archivo elegido, con los tonos de la app. */
@Composable
fun BackupDialogs(viewModel: BackupViewModel, onChooseOther: () -> Unit) {
    val dialog by viewModel.dialog.collectAsStateWithLifecycle()
    BackupDialogContent(
        dialog = dialog ?: return,
        onAdd = viewModel::add,
        onChooseOther = {
            viewModel.closeDialog()
            onChooseOther()
        },
        onDismiss = viewModel::closeDialog
    )
}

@Composable
internal fun BackupDialogContent(
    dialog: BackupDialog,
    onAdd: (Backup, withSettings: Boolean) -> Unit,
    onChooseOther: () -> Unit,
    onDismiss: () -> Unit
) = BookTheme(palette = null) {
    when (dialog) {
        is BackupDialog.Confirm ->
            if (dialog.summary.changesNothing) {
                PaperDialog(
                    title = stringResource(R.string.backup_nothing_new_title),
                    onDismiss = onDismiss,
                    picture = { SuitcaseOnShelf(isFull = true) },
                    buttons = {
                        ObiButton(
                            text = stringResource(R.string.missing_close),
                            onClick = onDismiss,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }
                ) {
                    Text(stringResource(R.string.backup_date, fullTime(dialog.backup.createdAt)))
                    Text(stringResource(R.string.backup_nothing_new))
                }
            } else {
                AddBackupDialog(dialog, onAdd, onDismiss)
            }

        is BackupDialog.NotABackup ->
            BadFileDialog(
                title = stringResource(R.string.backup_not_a_backup_title),
                message = stringResource(R.string.backup_not_a_backup, dialog.fileName),
                onChooseOther = onChooseOther,
                onDismiss = onDismiss
            )

        is BackupDialog.TooNew ->
            BadFileDialog(
                title = stringResource(R.string.backup_too_new_title),
                message = stringResource(R.string.backup_too_new, dialog.fileName),
                onChooseOther = onChooseOther,
                onDismiss = onDismiss
            )

        is BackupDialog.Unreadable ->
            BadFileDialog(
                title = stringResource(R.string.backup_unreadable_title),
                message = stringResource(R.string.backup_unreadable, dialog.fileName),
                onChooseOther = onChooseOther,
                onDismiss = onDismiss
            )
    }
}

/** Antes de sumar (V35): qué va a cambiar y que no se borra nada. */
@Composable
private fun AddBackupDialog(
    dialog: BackupDialog.Confirm,
    onAdd: (Backup, withSettings: Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    var withSettings by rememberSaveable { mutableStateOf(true) }
    PaperDialog(
        title = stringResource(R.string.backup_add_title),
        onDismiss = onDismiss,
        picture = { SuitcaseOnShelf(isFull = true) },
        buttons = {
            ButtonRow {
                PaperButton(
                    text = stringResource(R.string.action_cancel),
                    onClick = onDismiss,
                    isSmall = true
                )
                ObiButton(
                    text = stringResource(R.string.backup_add),
                    onClick = { onAdd(dialog.backup, withSettings) },
                    isSmall = true
                )
            }
        }
    ) {
        Text(stringResource(R.string.backup_date, fullTime(dialog.backup.createdAt)))
        Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
            changes(dialog.summary).forEachIndexed { index, change ->
                Change(change, ChangeColors[index % ChangeColors.size])
            }
        }
        Text(stringResource(R.string.backup_nothing_removed))
        PaperCheck(
            text = stringResource(R.string.backup_with_settings),
            checked = withSettings,
            onCheckedChange = { withSettings = it }
        )
    }
}

private val ChangeColors = listOf(Color(0xFF23756D), Color(0xFFB8436A), Color(0xFFC98A2B))

/** Lo que cambia, dicho con palabras. Lo que es cero no se dice. */
@Composable
private fun changes(summary: MergeSummary): List<String> {
    val changes =
        listOfNotNull(
            summary.newVolumeCount.takeIf { it > 0 }?.let { count ->
                stringResource(
                    R.string.backup_new_volumes,
                    pluralStringResource(R.plurals.backup_volumes, count, count),
                    pluralStringResource(
                        R.plurals.backup_series,
                        summary.seriesOfNewVolumesCount,
                        summary.seriesOfNewVolumesCount
                    )
                )
            },
            summary.updatedVolumeCount.takeIf { it > 0 }?.let { count ->
                pluralStringResource(R.plurals.backup_updated_volumes, count, count)
            },
            summary.newBookmarkCount.takeIf { it > 0 }?.let { count ->
                pluralStringResource(R.plurals.backup_new_bookmarks, count, count)
            }
        )
    // Un estado o una favorita, por ejemplo.
    return changes.ifEmpty { listOf(stringResource(R.string.backup_other_changes)) }
}

/** Un cambio, con un lomo delante. */
@Composable
private fun Change(text: String, color: Color) {
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Spacer(
            Modifier
                // A la altura de la primera línea, también con la letra grande.
                .padding(top = with(LocalDensity.current) { 5.sp.toDp() })
                .size(width = 9.dp, height = 14.dp)
                .background(color, RoundedCornerShape(1.dp))
        )
        Text(text)
    }
}

/** El archivo no sirve (V36): por qué, y elegir otro. */
@Composable
private fun BadFileDialog(
    title: String,
    message: String,
    onChooseOther: () -> Unit,
    onDismiss: () -> Unit
) = PaperDialog(
    title = title,
    onDismiss = onDismiss,
    picture = { SuitcaseOnShelf(isFull = false) },
    buttons = {
        ButtonRow {
            PaperButton(
                text = stringResource(R.string.action_close),
                onClick = onDismiss,
                isSmall = true
            )
            ObiButton(
                text = stringResource(R.string.backup_choose_other),
                onClick = onChooseOther,
                isSmall = true
            )
        }
    }
) {
    Text(message)
}

@Composable
private fun SuitcaseOnShelf(isFull: Boolean) {
    Column(
        Modifier
            .fillMaxWidth()
            .background(LocalBookColors.current.background)
            .padding(top = 20.dp)
    ) {
        Suitcase(isFull, Modifier.align(Alignment.CenterHorizontally).width(150.dp))
        ShelfBoard(isThick = true)
    }
}
