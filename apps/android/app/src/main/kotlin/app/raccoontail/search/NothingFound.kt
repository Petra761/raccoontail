package app.raccoontail.search

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.emptySpot
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.ui.components.Spine

/** Un libro de los que rodean el hueco: 0xRRGGBB y su alto. */
private class Neighbor(val color: Int, val height: Dp)

private val Before =
    listOf(
        Neighbor(0x3A68A4, 96.dp),
        Neighbor(0x23756D, 104.dp),
        Neighbor(0x8A6415, 90.dp),
        Neighbor(0xB8436A, 108.dp)
    )
private val After =
    listOf(
        Neighbor(0x69499A, 100.dp),
        Neighbor(0x3A68A4, 94.dp),
        Neighbor(0x8A6415, 90.dp),
        Neighbor(0xB8436A, 108.dp)
    )

/** Nada coincide: en la repisa queda el hueco del libro que se buscaba. */
@Composable
internal fun NothingFound(query: String) {
    val colors = LocalBookColors.current
    Column(
        // TalkBack lo lee al aparecer: el foco sigue en el campo.
        modifier =
            Modifier.fillMaxWidth().padding(horizontal = ScreenMargin).semantics {
                liveRegion = LiveRegionMode.Polite
            },
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        EmptySpotOnShelf(query)
        Text(
            text = stringResource(R.string.search_nothing_title, query),
            modifier = Modifier.padding(top = 18.dp, bottom = 6.dp).semantics { heading() },
            style = WorkTitleStyle,
            textAlign = TextAlign.Center
        )
        Text(
            text = stringResource(R.string.search_nothing),
            color = colors.onBackgroundSoft,
            style = MaterialTheme.typography.bodyLarge,
            textAlign = TextAlign.Center
        )
    }
}

/** El hueco de un libro en una repisa llena, con su nombre. Es un dibujo. */
@Composable
internal fun EmptySpotOnShelf(name: String, size: DpSize = DpSize(112.dp, 150.dp)) {
    val colors = LocalBookColors.current
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Row(
            modifier = Modifier.clearAndSetSemantics {},
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            Before.forEach { NeighborSpine(it) }
            Box(
                modifier =
                    Modifier
                        .padding(horizontal = 4.dp)
                        .size(size)
                        .emptySpot(colors.onBackgroundSoft, width = 2.5.dp)
                        .padding(8.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = name,
                    color = colors.onBackgroundSoft,
                    autoSize = TextAutoSize.StepBased(minFontSize = 12.sp, maxFontSize = 20.sp),
                    fontFamily = DisplayFont,
                    textAlign = TextAlign.Center,
                    overflow = TextOverflow.Ellipsis,
                    maxLines = 4
                )
            }
            After.forEach { NeighborSpine(it) }
        }
        ShelfBoard()
    }
}

@Composable
private fun NeighborSpine(book: Neighbor) {
    Spine(book.color, number = null, modifier = Modifier.width(19.dp).height(book.height))
}
