package app.raccoontail.volume

import android.content.res.Configuration
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts.OpenDocument
import androidx.activity.result.contract.ActivityResultContracts.PickVisualMedia
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.data.series.FileLocation
import app.raccoontail.design.BookTheme
import app.raccoontail.design.ButtonRow
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.OptionCard
import app.raccoontail.design.OptionRows
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperDialog
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.TabSheet
import app.raccoontail.design.bookEdge
import app.raccoontail.design.emptySpot
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.formatVolume
import app.raccoontail.keepReadPermission
import app.raccoontail.shelf.VolumeStatusSample
import app.raccoontail.shelf.previewShelf
import app.raccoontail.shelf.shortNumber
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.PaperSlip
import app.raccoontail.ui.components.Spine
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.volumeName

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

    var volumeToRelink by rememberSaveable { mutableStateOf<Long?>(null) }
    val resolver = LocalContext.current.contentResolver
    val bookPicker =
        rememberLauncherForActivityResult(OpenDocument()) { book ->
            val volumeId = volumeToRelink
            volumeToRelink = null
            if (book != null && volumeId != null) {
                resolver.keepReadPermission(book)
                viewModel.relink(volumeId, book.toString())
            }
        }

    val current = dialog ?: return
    // Cada tomo tiene sus colores, y no siempre son los de la pantalla de detrás.
    BookTheme(rememberBookPalette(current.volume.spineColor, current.volume.accentColor)) {
        when (current) {
            is VolumeDialog.Menu -> VolumeMenu(current, viewModel, onSeries, onIdentify)

            is VolumeDialog.ChooseFile ->
                ChooseFileSheet(current, viewModel::read, viewModel::closeDialog)

            is VolumeDialog.Missing ->
                MissingDialog(
                    dialog = current,
                    onRelink = {
                        volumeToRelink = current.volume.id
                        bookPicker.launch(BookTypes)
                    },
                    onDismiss = viewModel::closeDialog
                )

            is VolumeDialog.OtherFile ->
                OtherFileDialog(
                    dialog = current,
                    onUse = { viewModel.useOtherFile(current.volume.id, current.file.uri) },
                    onDismiss = viewModel::closeDialog
                )

            is VolumeDialog.FileInfo -> FilesDialog(current, viewModel::closeDialog)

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
    TabSheet(
        title = volumeName(volume.number, withoutNumber = series.title),
        onDismiss = viewModel::closeDialog,
        picture = { PeekingCover(volume, series.title) }
    ) {
        if (volume.number != null) SheetSubtitle(series.title)
        StatusOptions(
            selected = volume.status,
            onSelect = { status -> viewModel.setStatus(series, volume, status) },
            modifier = Modifier.padding(bottom = 14.dp)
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
            MenuRow(R.drawable.ic_choose_file, stringResource(R.string.volume_choose_file)) {
                viewModel.chooseFile(volume)
            }
        }
        MenuRow(R.drawable.ic_identify, stringResource(R.string.identify_title)) {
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

/** El tomo, asomado por detrás de la hoja. Es un adorno: el título ya dice cuál es. */
@Composable
private fun PeekingCover(volume: ShelfVolume, title: String) {
    Box(
        Modifier
            .padding(end = 6.dp)
            .size(width = 66.dp, height = 74.dp)
            .clipToBounds()
            // La portada es más alta que el hueco: el resto queda detrás del papel.
            .wrapContentHeight(Alignment.Top, unbounded = true)
    ) {
        BookCover(volume.coverPath, Modifier.fillMaxWidth().bookEdge(), title)
    }
}

/** De qué obra es, debajo del título de una hoja. */
@Composable
internal fun SheetSubtitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(bottom = 10.dp),
        color = LocalBookColors.current.onPaperSoft,
        style = MaterialTheme.typography.bodyMedium,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
internal fun StatusOptions(
    selected: ReadingStatus,
    onSelect: (ReadingStatus) -> Unit,
    modifier: Modifier = Modifier
) {
    OptionRows(
        name = stringResource(R.string.filter_status),
        options = ReadingStatus.entries,
        chosen = selected,
        modifier = modifier
    ) { status, itemModifier, bandOffset ->
        OptionCard(
            label = statusName(status),
            selected = status == selected,
            onClick = { onSelect(status) },
            modifier = itemModifier,
            bandOffset = bandOffset
        ) {
            VolumeStatusSample(status)
        }
    }
}

@Composable
private fun MenuRow(icon: Int, text: String, onClick: () -> Unit) {
    val line = LocalBookColors.current.paperStrong
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .drawBehind { drawRect(line, size = Size(size.width, 1.dp.toPx())) }
                .heightIn(min = 52.dp)
                .padding(horizontal = 2.dp, vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = null,
            modifier = Modifier.size(28.dp)
        )
        Text(text, style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp))
    }
}

/** Algunas apps de archivos no saben que un .epub es un libro, y le ponen otro tipo. */
private val BookTypes = arrayOf("application/epub+zip", "application/octet-stream")

/**
 * Archivo no encontrado (V10): dónde estaba, el hueco que deja en la repisa y volver a enlazarlo.
 */
@Composable
internal fun MissingDialog(
    dialog: VolumeDialog.Missing,
    onRelink: () -> Unit,
    onDismiss: () -> Unit
) {
    val location = dialog.location
    val folder = folderPath(location)
    PaperDialog(
        title = stringResource(R.string.missing_title),
        onDismiss = onDismiss,
        picture = { MissingSpot(dialog.volume, dialog.series) },
        buttons = {
            ButtonRow {
                PaperButton(
                    text = stringResource(R.string.action_close),
                    onClick = onDismiss,
                    isSmall = true
                )
                ObiButton(
                    text = stringResource(R.string.missing_relink),
                    onClick = onRelink,
                    isSmall = true
                )
            }
        }
    ) {
        Text(
            if (folder == null) {
                stringResource(R.string.missing_text_no_folder, location.fileName)
            } else {
                stringResource(R.string.missing_text, location.fileName, folder)
            }
        )
    }
}

/** El archivo elegido es otro (V37): en qué punto se sigue y qué pasa con los marcadores. */
@Composable
internal fun OtherFileDialog(
    dialog: VolumeDialog.OtherFile,
    onUse: () -> Unit,
    onDismiss: () -> Unit
) = PaperDialog(
    title =
        dialog.volume.number?.let {
            stringResource(R.string.relink_other_title, formatVolume(it, currentLocale()))
        } ?: stringResource(R.string.relink_other_title_book),
    onDismiss = onDismiss,
    picture = { MissingSpot(dialog.volume, dialog.series) },
    buttons = {
        ButtonRow {
            PaperButton(
                text = stringResource(R.string.action_cancel),
                onClick = onDismiss,
                isSmall = true
            )
            ObiButton(
                text = stringResource(R.string.review_use_this),
                onClick = onUse,
                isSmall = true
            )
        }
    }
) {
    Text(stringResource(R.string.relink_other, dialog.file.fileName))
    val point =
        dialog.file.progression?.let {
            stringResource(R.string.relink_same_point, formatPercent(it))
        }
    val count = dialog.file.bookmarkCount
    val bookmarks =
        if (count == 0) null else pluralStringResource(R.plurals.relink_bookmarks, count, count)
    val rest = listOfNotNull(point, bookmarks)
    if (rest.isNotEmpty()) Text(rest.joinToString(" "))
}

/** El hueco del tomo entre sus vecinos. Es un dibujo: TalkBack no lo lee. */
@Composable
private fun MissingSpot(volume: ShelfVolume, series: ShelfSeries?) {
    val colors = LocalBookColors.current
    val volumes = series?.volumes.orEmpty()
    val index = volumes.indexOfFirst { it.id == volume.id }
    Column(
        Modifier
            .fillMaxWidth()
            .background(colors.background)
            .padding(top = 20.dp)
            .clearAndSetSemantics {}
    ) {
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            volumes.getOrNull(index - 1)?.let { Neighbor(it) }
            Box(
                modifier =
                    Modifier
                        .size(width = 62.dp, height = 93.dp)
                        .emptySpot(colors.onBackgroundSoft, width = 2.5.dp),
                contentAlignment = Alignment.Center
            ) {
                shortNumber(volume)?.let {
                    Text(
                        text = it,
                        color = colors.onBackgroundSoft,
                        fontFamily = DisplayFont,
                        // Fijo: el hueco no crece con la letra.
                        fontSize = with(LocalDensity.current) { 22.dp.toSp() },
                        softWrap = false
                    )
                }
            }
            if (index >= 0) volumes.getOrNull(index + 1)?.let { Neighbor(it) }
        }
        ShelfBoard(isThick = true)
    }
}

@Composable
private fun Neighbor(volume: ShelfVolume) = Spine(
    color = volume.spineColor,
    number = shortNumber(volume),
    modifier = Modifier.size(width = 26.dp, height = 88.dp)
)

@Composable
internal fun FilesDialog(dialog: VolumeDialog.FileInfo, onDismiss: () -> Unit) {
    InfoDialog(stringResource(R.string.volume_file), onDismiss) {
        for (location in dialog.locations) FilePaper(location)
    }
}

/** Un archivo en su papelito: cómo se llama y dónde está. */
@Composable
private fun FilePaper(location: FileLocation) {
    val colors = LocalBookColors.current
    PaperSlip {
        // No se corta: el tomo suele ir al final.
        Text(location.fileName, style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp))
        Text(
            text =
                folderPath(location)?.let { stringResource(R.string.file_folder, it) }
                    ?: stringResource(R.string.file_no_folder),
            color = colors.onPaperSoft,
            style = MaterialTheme.typography.bodyMedium
        )
    }
}

/** Un aviso que solo se puede cerrar. */
@Composable
private fun InfoDialog(
    title: String,
    onDismiss: () -> Unit,
    picture: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = PaperDialog(
    title = title,
    onDismiss = onDismiss,
    buttons = {
        ObiButton(
            text = stringResource(R.string.missing_close),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth()
        )
    },
    picture = picture,
    content = content
)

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
private fun StatusOptionsPreview() {
    RaccoonTailTheme {
        Surface(color = LocalBookColors.current.paper) {
            Column(Modifier.padding(16.dp)) {
                StatusOptions(previewShelf().first().status, onSelect = {})
                MenuRow(R.drawable.ic_info, stringResource(R.string.volume_file), onClick = {})
            }
        }
    }
}
