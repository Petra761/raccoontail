package app.raccoontail.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.dashedBorder
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.MatchSource
import app.raccoontail.domain.PAPER_SPINE
import app.raccoontail.domain.SearchMatch
import app.raccoontail.domain.SearchResults
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.shelf.BackgroundNumber
import app.raccoontail.shelf.CoverMark
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.ShelfCover
import app.raccoontail.shelf.isMissing
import app.raccoontail.shelf.seriesProgress
import app.raccoontail.shelf.seriesTint
import app.raccoontail.shelf.shortNumber
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.Spine

private val CoverWidth = 96.dp
private val WindowHeight = 164.dp
private val SpineWidth = 19.dp
private val SpineHeight = 104.dp

/** Los lomos que se ven de una serie sin un tomo concreto. */
private const val MOST_SPINES = 5

/**
 * Una obra encontrada.
 *
 * @property volume el tomo que se puede abrir directamente, o `null` si solo se va a su ficha.
 */
internal data class Showcase(
    val series: ShelfSeries,
    val volume: ShelfVolume?,
    val match: SearchMatch?
) {
    /** Una serie puede salir con varios tomos. */
    val key: String get() = "${series.id} ${volume?.id}"
}

/** Junta cada serie con sus tomos encontrados. Los libros sueltos van al final. */
internal fun SearchResults.showcases(): List<Showcase> {
    val volumesBySeries = volumes.groupBy { it.series.id }
    val inSeries =
        series.flatMap { (series, match) ->
            volumesBySeries[series.id]?.map { Showcase(series, it.volume, match) }
                ?: listOf(Showcase(series, volume = null, match))
        }
    val books =
        volumes
            .filter { it.series.isStandalone }
            .map { Showcase(it.series, it.volume, it.match) }
    return inSeries + books
}

/**
 * El escaparate de una obra, con el color de su portada. Tocar el libro lo abre; tocar el resto
 * lleva a su ficha, salvo en los libros sueltos, que no tienen.
 */
@Composable
internal fun ResultShowcase(showcase: Showcase, actions: ShelfActions, modifier: Modifier) {
    val (series, volume) = showcase
    val shown = volume ?: series.currentVolume
    Column(modifier.padding(horizontal = ScreenMargin).padding(bottom = 14.dp)) {
        Box(
            Modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp))
                .background(seriesTint(shown))
        ) {
            if (volume != null) {
                shortNumber(volume)?.let {
                    // No cuenta para el alto del escaparate.
                    Box(Modifier.matchParentSize()) {
                        BackgroundNumber(
                            number = it,
                            color = rgb(volume.spineColor ?: PAPER_SPINE).copy(alpha = 0.2f),
                            modifier =
                                Modifier.align(Alignment.TopEnd).offset(x = (-4).dp, y = (-26).dp),
                            size = 120.dp
                        )
                    }
                }
            }
            Row(
                modifier =
                    Modifier
                        .height(IntrinsicSize.Min)
                        .heightIn(min = WindowHeight)
                        .padding(start = 12.dp),
                verticalAlignment = Alignment.Bottom
            ) {
                if (volume == null) {
                    LastSpines(series)
                } else {
                    ShelfCover(
                        series = series,
                        volume = volume,
                        actions = actions,
                        modifier = Modifier.width(CoverWidth).missingOutline(volume),
                        mark = CoverMark.STATE
                    )
                }
                Description(
                    showcase = showcase,
                    modifier =
                        Modifier
                            .weight(1f)
                            .fillMaxHeight()
                            .clickable(role = Role.Button) {
                                if (series.isStandalone) {
                                    actions.onOpen(series, shown)
                                } else {
                                    actions.onSeries(series.id)
                                }
                            }
                )
            }
        }
        ShelfBoard()
    }
}

@Composable
private fun Modifier.missingOutline(volume: ShelfVolume): Modifier =
    if (volume.isMissing) dashedBorder(LocalBookColors.current.onBackgroundSoft) else this

@Composable
private fun LastSpines(series: ShelfSeries) {
    Row(
        horizontalArrangement = Arrangement.spacedBy(2.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (volume in series.volumes.takeLast(MOST_SPINES)) {
            Spine(
                color = volume.spineColor,
                number = shortNumber(volume),
                modifier = Modifier.width(SpineWidth).height(SpineHeight)
            )
        }
    }
}

@Composable
private fun Description(showcase: Showcase, modifier: Modifier) {
    val (series, volume, match) = showcase
    val colors = LocalBookColors.current
    val detailStyle =
        MaterialTheme.typography.bodyMedium.copy(color = colors.onBackground.copy(alpha = 0.85f))
    Row(
        modifier = modifier.padding(start = 14.dp, top = 12.dp, end = 8.dp, bottom = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
            val title = WorkTitleStyle.copy(color = colors.onBackground)
            if (match?.source == MatchSource.MAIN_TITLE) {
                MarkedText(match, title)
            } else {
                PlainText(series.title, title)
            }
            // Sin esto no se entendería por qué sale una serie que se llama de otra forma.
            when (match?.source) {
                MatchSource.OTHER_TITLE ->
                    MarkedText(match, detailStyle, sentence = R.string.search_match_title)

                MatchSource.FILE_NAME ->
                    MarkedText(match, detailStyle, sentence = R.string.search_match_file)

                else -> Unit
            }
            PlainText(detail(series, volume), detailStyle)
            if (volume?.isMissing == true) {
                PlainText(
                    text = stringResource(R.string.series_missing_file),
                    style =
                        detailStyle.copy(
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                )
            }
        }
        if (!series.isStandalone) {
            Icon(
                painter = painterResource(R.drawable.ic_chevron_right),
                contentDescription = null,
                tint = colors.onBackground
            )
        }
    }
}

@Composable
private fun PlainText(text: String, style: TextStyle) {
    Text(text = text, style = style)
}

/** "Tomo 2 de 8" o, si no es el tomo por el que se va, "Tomo 5 · Pendiente". */
@Composable
private fun detail(series: ShelfSeries, volume: ShelfVolume?): String {
    val number = volume?.let { shortNumber(it) }
    return if (series.isStandalone || number == null || volume.id == series.currentVolume.id) {
        seriesProgress(series)
    } else {
        stringResource(R.string.main_volume_progress, number, statusName(volume.status))
    }
}
