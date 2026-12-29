package app.raccoontail.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.CustomAccessibilityAction
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.customActions
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.flight.coverPlace
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.ProgressBand

/** Lo que falta se ve a medias. */
private const val MISSING_ALPHA = 0.5f

/** Lo que lleva encima una portada del estante. */
enum class CoverMark {
    NONE,

    /** La faja con lo leído, solo si se está leyendo. */
    PROGRESS,

    /** Su número y, si se está leyendo o es el que sigue, la faja. */
    BAND,

    /** Siempre la faja, con su número y cómo está: "Pendiente", "38 %"... */
    STATE
}

/** Portada de un tomo del estante: tocarla abre el libro y mantenerla pulsada, su menú. */
@Composable
fun ShelfCover(
    series: ShelfSeries,
    volume: ShelfVolume,
    actions: ShelfActions,
    modifier: Modifier = Modifier,
    mark: CoverMark = CoverMark.NONE
) {
    val description = volumeDescription(series, volume)
    val options = stringResource(R.string.volume_options)
    Box(
        modifier =
            modifier
                .coverPlace(volume.id)
                .combinedClickable(
                    onLongClickLabel = options,
                    onLongClick = { actions.onMenu(series, volume) },
                    onClick = { actions.onOpen(series, volume) }
                ).semantics {
                    contentDescription = description
                    customActions =
                        listOf(
                            CustomAccessibilityAction(options) {
                                actions.onMenu(series, volume)
                                true
                            }
                        )
                }
    ) {
        BookCover(
            path = volume.coverPath,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .bookEdge()
                    .alpha(if (volume.isMissing) MISSING_ALPHA else 1f),
            title = series.title
        )
        when (mark) {
            CoverMark.NONE -> Unit

            CoverMark.PROGRESS ->
                if (volume.status == ReadingStatus.READING) BandOrNumber(series, volume)

            CoverMark.BAND -> BandOrNumber(series, volume)

            CoverMark.STATE ->
                ProgressBand(
                    text =
                        if (volume.status == ReadingStatus.READING) {
                            progressText(volume)
                        } else {
                            statusName(volume.status)
                        },
                    isNext = false,
                    modifier = Modifier.align(Alignment.BottomStart).padding(bottom = 9.dp),
                    number = shortNumber(volume),
                    spineColor = volume.spineColor
                )
        }
        if (volume.isMissing) MissingIcon(Modifier.align(Alignment.TopEnd))
    }
}

/** La sombra y el brillo del lomo, a la izquierda de una portada de pie. */
fun Modifier.bookEdge() = drawWithContent {
    drawContent()
    val shade = 2.dp.toPx()
    drawRect(Color.Black.copy(alpha = 0.3f), size = Size(shade, size.height))
    drawRect(
        color = Color.White.copy(alpha = 0.22f),
        topLeft = Offset(shade, 0f),
        size = Size(3.dp.toPx(), size.height)
    )
}

@Composable
private fun BoxScope.BandOrNumber(series: ShelfSeries, volume: ShelfVolume) {
    val number = shortNumber(volume)
    val position = Modifier.align(Alignment.BottomStart).padding(bottom = 9.dp)
    when {
        volume.status == ReadingStatus.READING ->
            ProgressBand(
                text = progressText(volume),
                isNext = false,
                modifier = position,
                number = number,
                spineColor = volume.spineColor
            )

        volume.id == series.upNext?.id ->
            ProgressBand(
                text = stringResource(R.string.shelf_next),
                isNext = true,
                modifier = position,
                number = number
            )

        number != null ->
            Text(
                text = number,
                modifier =
                    position
                        .clearAndSetSemantics {}
                        .background(MaterialTheme.colorScheme.background)
                        .padding(horizontal = 6.dp),
                color = MaterialTheme.colorScheme.onBackground,
                fontFamily = DisplayFont,
                // Fijo: no puede tapar la portada.
                fontSize = with(LocalDensity.current) { 13.dp.toSp() },
                lineHeight = with(LocalDensity.current) { 20.dp.toSp() },
                maxLines = 1
            )
    }
}

@Composable
private fun MissingIcon(modifier: Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_error),
        contentDescription = null,
        modifier =
            modifier
                .padding(4.dp)
                .background(MaterialTheme.colorScheme.background, CircleShape)
                .padding(2.dp)
                .size(18.dp),
        tint = MaterialTheme.colorScheme.error
    )
}
