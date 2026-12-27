package app.raccoontail.volume

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.series.CoverOptions
import app.raccoontail.data.series.FileCover
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.formatVolume
import app.raccoontail.shelf.SheetMargin
import app.raccoontail.shelf.ShelfSheet
import app.raccoontail.shelf.previewShelf
import app.raccoontail.ui.components.SelectableCover
import app.raccoontail.ui.components.SelectableCoverPadding
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.languageName

/** Con este ancho caben tres en un celular corriente. */
private val CoverWidth = 88.dp

/** Lo que ocupa cada opción. Crece con la letra, para que "catálogo" no se parta. */
private val ChoiceWidth: Dp
    @Composable
    get() {
        val coverAndBorder = CoverWidth + SelectableCoverPadding * 2
        return coverAndBorder * LocalDensity.current.fontScale.coerceIn(1f, 1.4f)
    }

/** Cambiar portada (V33). Tocar una la pone al momento: el cambio se puede deshacer. */
@Composable
internal fun CoverSheet(
    dialog: VolumeDialog.Cover,
    onChoose: (path: String, source: CoverSource) -> Unit,
    onPickImage: () -> Unit,
    onDismiss: () -> Unit
) {
    val number = dialog.volume.number
    val title =
        if (number == null) {
            stringResource(R.string.cover_title_book)
        } else {
            stringResource(R.string.cover_title, formatVolume(number, currentLocale()))
        }
    ShelfSheet(title, onDismiss) {
        Text(
            text = dialog.series.title,
            modifier = Modifier.padding(horizontal = SheetMargin),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        CoverChoices(dialog, onChoose, onPickImage)
    }
}

/** Las portadas que hay y, al final, elegir una imagen del celular. */
@Composable
internal fun CoverChoices(
    dialog: VolumeDialog.Cover,
    onChoose: (path: String, source: CoverSource) -> Unit,
    onPickImage: () -> Unit
) {
    val options = dialog.options
    val catalogCover = options.catalog?.coverPath
    Column(Modifier.padding(horizontal = SheetMargin, vertical = 12.dp)) {
        FlowRow(
            modifier = Modifier.selectableGroup(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            @Composable
            fun Choice(path: String, name: String, source: CoverSource) =
                CoverChoice(path, name, path == options.current) { onChoose(path, source) }

            if (options.isCurrentElsewhere) CurrentCover(options.current)
            for (file in options.files) {
                Choice(file.path, fileCoverName(file, options.files), CoverSource.FILE)
            }
            if (catalogCover != null) {
                val name = stringResource(R.string.identify_cover_catalog)
                Choice(catalogCover, name, CoverSource.CATALOG)
            } else if (dialog.isDownloading) {
                DownloadingCover()
            }
            options.user?.let {
                Choice(it, stringResource(R.string.cover_user), CoverSource.USER)
            }
            PickImage(isAnother = options.user != null, onClick = onPickImage)
        }
        if (dialog.catalogFailed) {
            Note(
                text = stringResource(R.string.cover_catalog_failed),
                // TalkBack lo lee al aparecer.
                modifier = Modifier.semantics { liveRegion = LiveRegionMode.Polite }
            )
        } else if (catalogCover != null && !dialog.series.isStandalone) {
            Note(stringResource(R.string.cover_catalog_note))
        }
    }
}

/** La que lleva puesta no es ninguna de las que se ofrecen: su archivo se reemplazó. */
private val CoverOptions.isCurrentElsewhere: Boolean
    get() =
        current != null &&
            current != user &&
            current != catalog?.coverPath &&
            files.none { it.path == current }

/** "Del archivo" o, si hay varios, en qué idioma está cada uno. */
@Composable
private fun fileCoverName(file: FileCover, all: List<FileCover>): String {
    if (all.size == 1) return stringResource(R.string.identify_cover_file)
    val language = languageName(file.language)
    // Con dos del mismo idioma, solo el nombre del archivo los distingue.
    return if (language == null || all.count { it.language == file.language } > 1) {
        file.fileName
    } else {
        stringResource(R.string.cover_file_in, language)
    }
}

@Composable
private fun CoverChoice(path: String, name: String, isSelected: Boolean, onClick: () -> Unit) {
    Column(
        modifier =
            Modifier
                .width(ChoiceWidth)
                .selectable(isSelected, role = Role.RadioButton, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        SelectableCover(path, isSelected, CoverWidth)
        ChoiceName(name, isSelected)
    }
}

/** Ya está puesta: se ve, pero tocarla no hace nada. */
@Composable
private fun CurrentCover(path: String?) {
    CoverChoice(path.orEmpty(), stringResource(R.string.cover_current), isSelected = true) {}
}

@Composable
private fun DownloadingCover() {
    Column(
        modifier = Modifier.width(ChoiceWidth),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(contentAlignment = Alignment.Center) {
            SelectableCover(path = null, isSelected = false, CoverWidth)
            CircularProgressIndicator()
        }
        ChoiceName(stringResource(R.string.cover_downloading), isSelected = false)
    }
}

@Composable
private fun PickImage(isAnother: Boolean, onClick: () -> Unit) {
    val lineColor = MaterialTheme.colorScheme.outline
    Column(
        modifier = Modifier.width(ChoiceWidth).clickable(role = Role.Button, onClick = onClick),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Box(
            modifier =
                Modifier
                    .padding(SelectableCoverPadding)
                    .width(CoverWidth)
                    .aspectRatio(2f / 3f)
                    .drawBehind {
                        val dash = 4.dp.toPx()
                        drawRoundRect(
                            color = lineColor,
                            cornerRadius = CornerRadius(4.dp.toPx()),
                            style =
                                Stroke(
                                    width = 1.dp.toPx(),
                                    pathEffect =
                                        PathEffect.dashPathEffect(floatArrayOf(dash, dash))
                                )
                        )
                    },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_image),
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
        ChoiceName(
            stringResource(if (isAnother) R.string.cover_pick_other else R.string.cover_pick),
            isSelected = false
        )
    }
}

@Composable
private fun ChoiceName(name: String, isSelected: Boolean) {
    Text(
        text = name,
        modifier = Modifier.padding(horizontal = 2.dp),
        style = MaterialTheme.typography.bodyMedium,
        fontWeight = if (isSelected) FontWeight.Bold else null,
        textAlign = TextAlign.Center,
        maxLines = 3,
        overflow = TextOverflow.Ellipsis
    )
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun CoverChoicesPreview() {
    val series = previewShelf().first()
    val file = FileCover("/es.jpg", "es.epub", "es")
    RaccoonTailTheme {
        Surface {
            CoverChoices(
                dialog =
                    VolumeDialog.Cover(
                        series,
                        series.volumes.first(),
                        CoverOptions(1, file.path, listOf(file), catalog = null, user = "/yo.jpg")
                    ),
                onChoose = { _, _ -> },
                onPickImage = {}
            )
        }
    }
}
