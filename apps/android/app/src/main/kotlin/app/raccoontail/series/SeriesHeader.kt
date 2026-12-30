package app.raccoontail.series

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.flight.appearsAfterCover
import app.raccoontail.flight.dropsBeside
import app.raccoontail.flight.growsUnderCover
import app.raccoontail.flight.landsHere
import app.raccoontail.flight.wrapsAfterCover
import app.raccoontail.shelf.BackgroundNumber
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.StandingCover
import app.raccoontail.shelf.progressText
import app.raccoontail.shelf.shortNumber
import app.raccoontail.shelf.statusName
import app.raccoontail.ui.components.ProgressBand
import app.raccoontail.ui.components.Spine
import app.raccoontail.ui.kindName
import kotlin.math.abs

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
        ShelfBoard(Modifier.growsUnderCover(), isThick = true)
        Column(
            modifier =
                Modifier
                    .appearsAfterCover()
                    .padding(horizontal = ScreenMargin)
                    .padding(top = 14.dp),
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
                Text(detail, color = LocalBookColors.current.onBackgroundSoft)
            }
        }
    }
}

/**
 * Es un adorno: TalkBack lee los tomos en la lista de abajo. Al cambiar el estado de un tomo, los
 * demás se corren hasta su nuevo sitio.
 */
@Composable
private fun HeaderShelf(series: ShelfSeries, showSpines: Boolean) {
    val current = series.currentVolume
    BoxWithConstraints(Modifier.fillMaxWidth().height(226.dp).clearAndSetSemantics {}) {
        val width = maxWidth.value.toInt()
        val (before, after) =
            remember(series, width, showSpines) { headerVolumes(series, width, showSpines) }
        shortNumber(current)?.let {
            BackgroundNumber(
                number = it,
                color = LocalBookColors.current.main.copy(alpha = 0.22f),
                modifier =
                    Modifier
                        .align(Alignment.TopEnd)
                        .offset(x = (-8).dp, y = (-26).dp)
                        .appearsAfterCover(slides = false),
                size = 150.dp
            )
        }
        // Una lista que no se desliza: mueve sola los que cambian de sitio.
        LazyRow(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(start = MARGIN.dp),
            horizontalArrangement = Arrangement.spacedBy(GAP.dp),
            verticalAlignment = Alignment.Bottom,
            userScrollEnabled = false
        ) {
            itemsIndexed(before + current + after, key = { _, it -> it.id }) { index, volume ->
                val distance = abs(index - before.size)
                Box(
                    Modifier
                        .animateItem()
                        .then(if (distance == 0) Modifier else Modifier.dropsBeside(distance))
                ) {
                    when {
                        volume.id == current.id -> CurrentCover(volume, series.title)
                        showSpines -> HeaderSpine(volume, series.title)
                        else -> StandingCover(volume, series.title, COVER_WIDTH.dp)
                    }
                }
            }
        }
    }
}

/** El tomo que vuela del estante a la ficha: el mismo de la cabecera, todavía sin faja. */
@Composable
fun FlyingHeaderCover(series: ShelfSeries) =
    StandingCover(series.currentVolume, series.title, CURRENT_WIDTH.dp)

/** El tomo por el que se va, con su faja. */
@Composable
private fun CurrentCover(volume: ShelfVolume, title: String) {
    // Al cambiarle la portada, el libro se da la vuelta y vuelve con la nueva.
    var shown by remember { mutableStateOf(volume) }
    val turn = remember { Animatable(1f) }
    LaunchedEffect(volume) {
        if (shown.coverPath != volume.coverPath) turn.animateTo(0f, tween(190))
        shown = volume
        turn.animateTo(1f, tween(230))
    }
    Box(Modifier.landsHere().graphicsLayer { scaleX = turn.value }) {
        StandingCover(shown, title, CURRENT_WIDTH.dp) {
            ProgressBand(
                text =
                    if (volume.status == ReadingStatus.READING) {
                        progressText(volume)
                    } else {
                        statusName(volume.status)
                    },
                isNext = false,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .padding(bottom = 20.dp)
                        .wrapsAfterCover(),
                spineColor = volume.spineColor
            )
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
