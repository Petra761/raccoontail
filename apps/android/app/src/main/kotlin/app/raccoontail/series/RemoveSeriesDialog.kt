package app.raccoontail.series

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperDialog
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.components.ShelfBoard
import app.raccoontail.ui.components.emptySpot
import app.raccoontail.ui.currentLocale

/** Los huecos que caben en el dibujo, también en un celular estrecho. */
private const val MAX_SPOTS = 5

private val SpotHeights = listOf(84.dp, 90.dp, 86.dp)

/** Pregunta antes de quitar una serie (V30): lo que se borra no se puede recuperar. */
@Composable
fun RemoveSeriesDialog(series: ShelfSeries, onRemove: () -> Unit, onDismiss: () -> Unit) {
    val volumeCount = series.volumes.size
    val fileCount = series.volumes.sumOf { it.availableFiles.size }
    PaperDialog(
        title = stringResource(R.string.remove_title, series.title),
        onDismiss = onDismiss,
        picture = { EmptyShelf(series.volumes.take(MAX_SPOTS)) },
        buttons = {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                PaperButton(
                    text = stringResource(R.string.remove_cancel),
                    onClick = onDismiss,
                    modifier = Modifier.weight(1f)
                )
                ObiButton(
                    text = stringResource(R.string.remove_confirm),
                    onClick = onRemove,
                    modifier = Modifier.weight(1f),
                    isDangerous = true
                )
            }
        }
    ) {
        Text(pluralStringResource(R.plurals.remove_text, volumeCount, volumeCount))
        // Si no queda ninguno en la carpeta, no hay archivos de los que hablar.
        if (fileCount > 0) {
            Text(
                text = pluralStringResource(R.plurals.remove_files, fileCount),
                color = LocalBookColors.current.onPaperSoft
            )
        }
    }
}

/** Cómo quedará la repisa: los huecos de los tomos. Es un dibujo: TalkBack no lo lee. */
@Composable
private fun EmptyShelf(volumes: List<ShelfVolume>) {
    val colors = LocalBookColors.current
    Column(
        Modifier.fillMaxWidth().background(colors.background).padding(top = 20.dp)
            .clearAndSetSemantics {}
    ) {
        Row(
            modifier = Modifier.align(Alignment.CenterHorizontally),
            horizontalArrangement = Arrangement.spacedBy(6.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            volumes.forEachIndexed { index, volume ->
                Box(
                    modifier =
                        Modifier
                            .width(40.dp)
                            .height(SpotHeights[index % SpotHeights.size])
                            .emptySpot(colors.onBackgroundSoft, width = 2.dp)
                            .padding(bottom = 6.dp),
                    contentAlignment = Alignment.BottomCenter
                ) {
                    volume.number?.let {
                        Text(
                            text = formatVolume(it, currentLocale()),
                            color = colors.onBackgroundSoft,
                            fontFamily = DisplayFont,
                            // Fijo: el hueco no crece con la letra.
                            fontSize = with(LocalDensity.current) { 13.dp.toSp() },
                            softWrap = false
                        )
                    }
                }
            }
        }
        ShelfBoard(isThick = true)
    }
}
