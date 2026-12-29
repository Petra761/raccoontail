package app.raccoontail.series

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.StandingCover
import app.raccoontail.shelf.progressText
import app.raccoontail.shelf.seriesTint
import app.raccoontail.shelf.shortNumber
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.ProgressBand
import app.raccoontail.ui.components.ShelfBoard
import app.raccoontail.ui.components.Spine
import app.raccoontail.ui.kindName

// Medidas de la cabecera, en dp.
private const val MARGIN = 16
private const val GAP = 4
private const val CURRENT_WIDTH = 132
private const val SPINE_WIDTH = 30
private const val COVER_WIDTH = 78
private const val MOST_BEFORE = 2

/** Los tomos que acompañan al actual en la cabecera, a su izquierda y a su derecha. */
data class HeaderVolumes(val before: List<ShelfVolume>, val after: List<ShelfVolume>)

/** Reparte los tomos de [series] en [width] dp. Sin [showSpines] solo van los que siguen. */
fun headerVolumes(series: ShelfSeries, width: Int, showSpines: Boolean): HeaderVolumes {
    val current = series.volumes.indexOf(series.currentVolume)
    val each = (if (showSpines) SPINE_WIDTH else COVER_WIDTH) + GAP
    val fit = (width - MARGIN * 2 - CURRENT_WIDTH).coerceAtLeast(0) / each
    val before = if (showSpines) minOf(current, MOST_BEFORE, fit) else 0
    return HeaderVolumes(
        before = series.volumes.subList(current - before, current),
        after = series.volumes.drop(current + 1).take(fit - before)
    )
}

/** La serie en su repisa y, debajo, sus nombres y cuánto se ha leído. */
@Composable
fun SeriesHeader(series: ShelfSeries, showSpines: Boolean) {
    Column(Modifier.fillMaxWidth()) {
        HeaderShelf(series, showSpines)
        ShelfBoard()
        Column(
            modifier = Modifier.padding(horizontal = ScreenMargin).padding(top = 14.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Text(
                text = series.title,
                modifier = Modifier.semantics { heading() },
                style = WorkTitleStyle.copy(fontSize = 22.sp, lineHeight = 28.sp)
            )
            val authors = series.authors.joinToString().ifEmpty { null }
            for (detail in listOfNotNull(
                series.secondTitle,
                listOfNotNull(authors, kindName(series.kind), readSoFar(series))
                    .joinToString(" · ")
            )) {
                Text(detail, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** Es un adorno: TalkBack lee los tomos en la lista de abajo. */
@Composable
private fun HeaderShelf(series: ShelfSeries, showSpines: Boolean) {
    val current = series.currentVolume
    BoxWithConstraints(
        Modifier.fillMaxWidth().height(226.dp).background(seriesTint(current))
    ) {
        val (before, after) = headerVolumes(series, maxWidth.value.toInt(), showSpines)
        Row(
            modifier = Modifier.align(Alignment.BottomStart).padding(start = MARGIN.dp),
            horizontalArrangement = Arrangement.spacedBy(GAP.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (volume in before) HeaderSpine(volume, series.title)
            StandingCover(current, series.title, CURRENT_WIDTH.dp) {
                ProgressBand(
                    text =
                        if (current.status == ReadingStatus.READING) {
                            progressText(current)
                        } else {
                            statusName(current.status)
                        },
                    isNext = false,
                    modifier = Modifier.align(Alignment.BottomCenter).padding(bottom = 20.dp)
                )
            }
            for (volume in after) {
                if (showSpines) {
                    HeaderSpine(volume, series.title)
                } else {
                    StandingCover(volume, series.title, COVER_WIDTH.dp)
                }
            }
        }
    }
}

@Composable
private fun HeaderSpine(volume: ShelfVolume, title: String) {
    Spine(
        color = volume.spineColor,
        number = shortNumber(volume),
        modifier = Modifier.width(SPINE_WIDTH.dp).height(176.dp),
        title = title
    )
}

/** "3 de 8 terminados" o, en un libro suelto, su estado. */
@Composable
private fun readSoFar(series: ShelfSeries): String = if (series.isStandalone) {
    statusName(series.status)
} else {
    pluralStringResource(
        R.plurals.series_finished,
        series.volumes.size,
        series.finishedCount,
        series.volumes.size
    )
}
