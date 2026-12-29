package app.raccoontail.volume

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.series.CoverOptions
import app.raccoontail.data.series.FileCover
import app.raccoontail.design.CardRows
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.SlidingObi
import app.raccoontail.design.TabSheet
import app.raccoontail.design.dashedBorder
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.formatVolume
import app.raccoontail.shelf.bookEdge
import app.raccoontail.shelf.previewShelf
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.COVER_RATIO
import app.raccoontail.ui.components.CoverCard
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.languageName

/** Con la letra normal caben tres en cada fila, y con la grande, dos. */
private const val PER_ROW = 3

/** Una ficha de la hoja: su dibujo y su nombre, y lo que pasa al tocarla. */
private class CoverOption(
    val name: String,
    val isSelected: Boolean = false,
    val modifier: Modifier = Modifier,
    val picture: @Composable () -> Unit
)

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
    TabSheet(title, onDismiss) {
        if (number != null) SheetSubtitle(dialog.series.title)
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

    fun choice(path: String, name: String, source: CoverSource): CoverOption {
        val isSelected = path == options.current
        return CoverOption(
            name = name,
            isSelected = isSelected,
            modifier =
                Modifier.selectable(isSelected, role = Role.RadioButton) {
                    onChoose(path, source)
                }
        ) { CoverPicture(path) }
    }
    val cards =
        buildList {
            if (options.isCurrentElsewhere) {
                // Ya está puesta: se ve, pero tocarla no hace nada.
                add(
                    CoverOption(
                        name = stringResource(R.string.cover_current),
                        isSelected = true,
                        modifier = Modifier.selectable(true, role = Role.RadioButton) {}
                    ) { CoverPicture(options.current) }
                )
            }
            for (file in options.files) {
                add(choice(file.path, fileCoverName(file, options.files), CoverSource.FILE))
            }
            if (catalogCover != null) {
                val name = stringResource(R.string.identify_cover_catalog)
                add(choice(catalogCover, name, CoverSource.CATALOG))
            } else if (dialog.isDownloading) {
                add(
                    CoverOption(stringResource(R.string.cover_downloading)) {
                        SlidingObi(Modifier.fillMaxWidth().aspectRatio(COVER_RATIO))
                    }
                )
            }
            options.user?.let {
                add(choice(it, stringResource(R.string.cover_user), CoverSource.USER))
            }
            val isAnother = options.user != null
            add(
                CoverOption(
                    name =
                        stringResource(
                            if (isAnother) R.string.cover_pick_other else R.string.cover_pick
                        ),
                    modifier = Modifier.clickable(role = Role.Button, onClick = onPickImage)
                ) { NewImage() }
            )
        }
    Column {
        CardRows(
            options = cards,
            modifier = Modifier.selectableGroup(),
            perRow = PER_ROW,
            sameHeight = true
        ) { card, itemModifier ->
            CoverCard(card.name, card.isSelected, itemModifier.then(card.modifier), card.picture)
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
private fun CoverPicture(path: String?) = BookCover(path, Modifier.fillMaxWidth().bookEdge())

/** El sitio de una portada que todavía no está. */
@Composable
private fun NewImage() {
    val color = LocalBookColors.current.onPaperSoft
    Box(
        modifier = Modifier.fillMaxWidth().aspectRatio(COVER_RATIO).dashedBorder(color),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(R.drawable.ic_image),
            contentDescription = null,
            modifier = Modifier.size(36.dp)
        )
    }
}

@Composable
private fun Note(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        modifier = modifier.padding(top = 12.dp),
        style = MaterialTheme.typography.bodyMedium,
        color = LocalBookColors.current.onPaperSoft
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
        Surface(color = LocalBookColors.current.paper) {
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
