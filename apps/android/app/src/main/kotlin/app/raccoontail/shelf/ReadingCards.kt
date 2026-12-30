package app.raccoontail.shelf

import androidx.compose.foundation.background
import androidx.compose.foundation.combinedClickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.compositeOver
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.bookEdge
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.ContinueReading
import app.raccoontail.domain.PAPER_SPINE
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.flight.coverPlace
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.KeepAtStart
import app.raccoontail.ui.components.ProgressBand
import app.raccoontail.ui.components.Spine

private val CardWidth = 330.dp
private val CardHeight = 206.dp
private val CardMargin = 14.dp
private val CurrentWidth = 122.dp
private val NextWidth = 78.dp
private val SpineWidth = 30.dp
private val SpineHeight = 164.dp
private val BookGap = 5.dp
private const val MOST_SPINES = 2

/** Cuánto se tiñe el fondo con el color del lomo. */
private const val TINT = 0.26f

/** El color de una serie, suave: el del lomo de [volume] sobre el fondo del tema. */
@Composable
fun seriesTint(volume: ShelfVolume): Color = coverTint(volume.spineColor)

/** Lo mismo, con el color del lomo que sale de una portada. */
@Composable
fun coverTint(spine: Int?): Color = rgb(spine ?: PAPER_SPINE)
    .copy(alpha = TINT)
    .compositeOver(MaterialTheme.colorScheme.background)

/** "Continúa leyendo": una tarjeta por serie en curso. Se deslizan de lado. */
@Composable
fun ReadingCards(
    cards: List<ContinueReading>,
    availableWidth: Dp,
    showSpines: Boolean,
    actions: ShelfActions
) {
    val list = rememberLazyListState()
    // Al volver de leer un libro, su serie pasa a ser la primera.
    KeepAtStart(list, firstKey = cards.firstOrNull()?.series?.id)
    LazyRow(
        state = list,
        contentPadding = PaddingValues(horizontal = ScreenMargin),
        horizontalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        items(cards, key = { it.series.id }, contentType = { "card" }) { card ->
            ReadingCard(card, minOf(CardWidth, availableWidth), showSpines, actions)
        }
    }
}

/** Toda la tarjeta abre el tomo actual. */
@Composable
private fun ReadingCard(
    card: ContinueReading,
    width: Dp,
    showSpines: Boolean,
    actions: ShelfActions
) {
    val (series, volume, next) = card
    Column(
        Modifier
            .width(width)
            .combinedClickable(
                onLongClickLabel = stringResource(R.string.volume_options),
                onLongClick = { actions.onMenu(series, volume) },
                onClick = { actions.onOpen(series, volume) }
            )
    ) {
        Box(
            Modifier
                .fillMaxWidth()
                .height(CardHeight)
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(seriesTint(volume))
        ) {
            shortNumber(volume)?.let {
                BackgroundNumber(
                    number = it,
                    color = rgb(volume.spineColor ?: PAPER_SPINE).copy(alpha = 0.28f),
                    modifier =
                        Modifier.align(Alignment.TopEnd).offset(x = (-6).dp, y = (-30).dp)
                )
            }
            Row(
                modifier = Modifier.align(Alignment.BottomStart).padding(start = CardMargin),
                horizontalArrangement = Arrangement.spacedBy(BookGap),
                verticalAlignment = Alignment.Bottom
            ) {
                if (showSpines) {
                    val before = series.volumes.takeWhile { it.id != volume.id }
                    for (previous in before.takeLast(spinesThatFit(width, next != null))) {
                        Spine(
                            color = previous.spineColor,
                            number = shortNumber(previous),
                            modifier = Modifier.width(SpineWidth).height(SpineHeight),
                            title = series.title
                        )
                    }
                }
                StandingCover(volume, series.title, CurrentWidth) {
                    ProgressBand(
                        text = progressText(volume),
                        isNext = false,
                        modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 18.dp),
                        spineColor = volume.spineColor
                    )
                }
                if (next != null) {
                    StandingCover(next, series.title, NextWidth) {
                        ProgressBand(
                            text = stringResource(R.string.shelf_next),
                            isNext = true,
                            modifier =
                                Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp),
                            number = shortNumber(next)
                        )
                    }
                }
            }
        }
        ShelfBoard()
        Text(
            text = series.title,
            modifier = Modifier.padding(top = 8.dp),
            style = WorkTitleStyle,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Text(
            text = volumeProgress(volume),
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

/** Los lomos que caben junto a las portadas: en un celular estrecho, menos. */
private fun spinesThatFit(cardWidth: Dp, hasNext: Boolean): Int {
    val covers = CurrentWidth + if (hasNext) BookGap + NextWidth else 0.dp
    val free = cardWidth - CardMargin * 2 - covers
    return (free / (SpineWidth + BookGap)).toInt().coerceIn(0, MOST_SPINES)
}

/** Una portada de pie que no se toca: lo hace la tarjeta entera. */
@Composable
fun StandingCover(
    volume: ShelfVolume,
    title: String,
    width: Dp,
    band: @Composable BoxScope.() -> Unit = {}
) {
    Box(Modifier.coverPlace(volume.id).width(width)) {
        BookCover(volume.coverPath, Modifier.fillMaxWidth().bookEdge(), title)
        band()
    }
}

/** El número del tomo, enorme, detrás de los libros. Es un adorno. */
@Composable
internal fun BackgroundNumber(number: String, color: Color, modifier: Modifier, size: Dp = 132.dp) {
    val density = LocalDensity.current
    Text(
        text = number,
        modifier = modifier.clearAndSetSemantics {},
        color = color,
        fontFamily = DisplayFont,
        // Fijo: no crece con la letra del sistema.
        fontSize = with(density) { size.toSp() },
        lineHeight = with(density) { (size * 1.2f).toSp() },
        softWrap = false,
        maxLines = 1
    )
}
