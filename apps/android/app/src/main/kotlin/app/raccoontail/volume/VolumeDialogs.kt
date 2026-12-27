package app.raccoontail.volume

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.series.FileLocation
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.shelf.SheetChoice
import app.raccoontail.shelf.SheetMargin
import app.raccoontail.shelf.ShelfSheet
import app.raccoontail.shelf.previewShelf
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.FileName
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.languageTitle
import app.raccoontail.ui.volumeName

/** Con la letra más grande que esto, los tres estados no caben en una fila. */
private const val LARGEST_FONT_FOR_ROW = 1.3f

/** Lo que haya que mostrar de un tomo, encima de cualquier pantalla. */
@Composable
fun VolumeDialogs(
    viewModel: VolumeActionsViewModel,
    onSeries: (seriesId: Long) -> Unit,
    onIdentify: (volumeId: Long) -> Unit
) {
    val dialog by viewModel.dialog.collectAsStateWithLifecycle()

    // Se recuerda aunque Android cierre la app mientras se elige la foto.
    var volumeForImage by rememberSaveable { mutableStateOf<Long?>(null) }
    val imagePicker =
        rememberLauncherForActivityResult(PickVisualMedia()) { image ->
            val volumeId = volumeForImage
            volumeForImage = null
            // Sin imagen se volvió atrás: la hoja sigue abierta.
            if (image != null && volumeId != null) {
                viewModel.chooseImage(volumeId, image.toString())
            }
        }

    when (val current = dialog) {
        null -> Unit

        is VolumeDialog.Menu -> VolumeMenu(current, viewModel, onSeries, onIdentify)

        is VolumeDialog.ChooseFile -> ChooseFileSheet(current, viewModel)

        is VolumeDialog.Missing -> MissingDialog(current.location, viewModel::closeDialog)

        is VolumeDialog.FileInfo -> FilesDialog(current.locations, viewModel::closeDialog)

        is VolumeDialog.Cover ->
            CoverSheet(
                dialog = current,
                onChoose = { path, source ->
                    viewModel.chooseCover(current.volume.id, path, source)
                },
                onPickImage = {
                    volumeForImage = current.volume.id
                    imagePicker.launch(PickVisualMediaRequest(PickVisualMedia.ImageOnly))
                },
                onDismiss = viewModel::closeDialog
            )
    }
}

/** Menú de un tomo: su estado y lo que se puede hacer con él. */
@Composable
private fun VolumeMenu(
    menu: VolumeDialog.Menu,
    viewModel: VolumeActionsViewModel,
    onSeries: (seriesId: Long) -> Unit,
    onIdentify: (volumeId: Long) -> Unit
) {
    val (series, volume) = menu
    ShelfSheet(
        title = volumeName(volume.number, withoutNumber = series.title),
        onDismiss = viewModel::closeDialog
    ) {
        if (volume.number != null) {
            Text(
                text = series.title,
                modifier = Modifier.padding(horizontal = SheetMargin),
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        StatusChoices(
            selected = volume.status,
            onSelect = { status -> viewModel.setStatus(series, volume, status) }
        )
        if (menu.fromShelf) {
            val isBook = series.isStandalone
            val text = if (isBook) R.string.volume_see_book else R.string.volume_see_series
            MenuRow(R.drawable.ic_list, stringResource(text)) {
                viewModel.closeDialog()
                onSeries(series.id)
            }
        }
        if (volume.number != null) {
            MenuRow(R.drawable.ic_done_all, stringResource(R.string.volume_finish_up_to)) {
                viewModel.finishUpTo(volume.id)
            }
        }
        if (volume.availableFiles.size > 1) {
            MenuRow(R.drawable.ic_translate, stringResource(R.string.volume_choose_file)) {
                viewModel.chooseFile(volume)
            }
        }
        MenuRow(R.drawable.ic_search, stringResource(R.string.identify_title)) {
            viewModel.closeDialog()
            onIdentify(volume.id)
        }
        MenuRow(R.drawable.ic_image, stringResource(R.string.cover_change)) {
            viewModel.changeCover(series, volume)
        }
        MenuRow(R.drawable.ic_info, stringResource(R.string.volume_file)) {
            viewModel.showFiles(volume)
        }
    }
}

@Composable
private fun StatusChoices(selected: ReadingStatus, onSelect: (ReadingStatus) -> Unit) {
    val statuses = ReadingStatus.entries
    if (LocalDensity.current.fontScale > LARGEST_FONT_FOR_ROW) {
        Column(Modifier.selectableGroup()) {
            for (status in statuses) {
                SheetChoice(statusName(status), status == selected, { onSelect(status) })
            }
        }
        return
    }
    SingleChoiceSegmentedButtonRow(
        Modifier.fillMaxWidth().padding(horizontal = SheetMargin, vertical = 12.dp)
    ) {
        statuses.forEachIndexed { index, status ->
            SegmentedButton(
                selected = status == selected,
                onClick = { onSelect(status) },
                shape = SegmentedButtonDefaults.itemShape(index, statuses.size)
            ) {
                Text(statusName(status), maxLines = 1)
            }
        }
    }
}

@Composable
private fun MenuRow(icon: Int, text: String, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 56.dp)
                .padding(horizontal = SheetMargin),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(text)
    }
}

/** Qué archivo leer de un tomo que tiene varios. El elegido se abre también la próxima vez. */
@Composable
private fun ChooseFileSheet(dialog: VolumeDialog.ChooseFile, viewModel: VolumeActionsViewModel) {
    var chosenId by rememberSaveable(dialog) { mutableLongStateOf(dialog.suggested.fileId) }
    ShelfSheet(stringResource(R.string.choose_file_title), viewModel::closeDialog) {
        val languages = dialog.files.map { it.language }
        Column(Modifier.selectableGroup()) {
            for (file in dialog.files) {
                // Con dos del mismo idioma, solo el nombre del archivo los distingue.
                val language =
                    languageTitle(file.language).takeIf {
                        languages.count(file.language::equals) ==
                            1
                    }
                SheetChoice(
                    name = language ?: file.fileName,
                    selected = file.fileId == chosenId,
                    onClick = { chosenId = file.fileId },
                    detail = file.progression?.let { formatPercent(it) }
                )
            }
        }
        Button(
            onClick = { viewModel.read(dialog.files.first { it.fileId == chosenId }) },
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetMargin, vertical = 16.dp)
        ) {
            Text(stringResource(R.string.choose_file_read))
        }
    }
}

@Composable
private fun MissingDialog(location: FileLocation, onDismiss: () -> Unit) {
    val folder = folderPath(location)
    InfoDialog(stringResource(R.string.missing_title), onDismiss) {
        Text(
            if (folder == null) {
                stringResource(R.string.missing_text_no_folder, location.fileName)
            } else {
                stringResource(R.string.missing_text, location.fileName, folder)
            }
        )
    }
}

@Composable
private fun FilesDialog(locations: List<FileLocation>, onDismiss: () -> Unit) {
    InfoDialog(stringResource(R.string.volume_file), onDismiss) {
        for (location in locations) {
            Column {
                FileName(location.fileName)
                Text(
                    folderPath(location)?.let { stringResource(R.string.file_folder, it) }
                        ?: stringResource(R.string.file_no_folder)
                )
            }
        }
    }
}

/** Un aviso que solo se puede cerrar. */
@Composable
private fun InfoDialog(title: String, onDismiss: () -> Unit, content: @Composable () -> Unit) {
    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title) },
        text = {
            Column(
                modifier = Modifier.verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                content()
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text(stringResource(R.string.missing_close)) }
        }
    )
}

/** "Novelas/Serie de ejemplo", o `null` si se abrió suelto. */
private fun folderPath(location: FileLocation): String? {
    val folderName = location.folderName ?: return null
    val inside = location.relativePath.substringBeforeLast('/', missingDelimiterValue = "")
    return if (inside.isEmpty()) folderName else "$folderName/$inside"
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun StatusChoicesPreview() {
    RaccoonTailTheme {
        Surface {
            Column {
                StatusChoices(previewShelf().first().status, onSelect = {})
                MenuRow(R.drawable.ic_info, stringResource(R.string.volume_file), onClick = {})
            }
        }
    }
}
