package app.raccoontail.shelf

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.bookEdge
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.flight.coverPlace
import app.raccoontail.ui.components.BookCover

private val ListCoverWidth = 52.dp

/** La vista de lista: la que más texto muestra. Tocar una serie abre su ficha. */
internal fun LazyListScope.shelfList(series: List<ShelfSeries>, actions: ShelfActions) {
    items(series, key = { it.id }, contentType = { "list" }) {
        SeriesItem(it, Modifier.animateItem(), onClick = { actions.onSeries(it.id) })
    }
}

@Composable
private fun SeriesItem(series: ShelfSeries, modifier: Modifier, onClick: () -> Unit) {
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .padding(horizontal = ScreenMargin)
                .dottedLine(LocalBookColors.current.line)
                .padding(vertical = 12.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BookCover(
            path = series.currentVolume.coverPath,
            modifier =
                Modifier
                    .coverPlace(series.currentVolume.id)
                    .width(ListCoverWidth)
                    .bookEdge()
        )
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = series.title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = WorkTitleStyle.copy(fontSize = 17.sp, lineHeight = 24.sp),
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )
                if (series.isFavorite) FavoriteMark(Modifier.padding(start = 6.dp))
            }
            for (detail in listOfNotNull(series.secondTitle, seriesProgress(series))) {
                Text(
                    text = detail,
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null
        )
    }
}

/** Una línea de puntos abajo, como las de los índices de los libros. */
internal fun Modifier.dottedLine(color: Color) = drawWithCache {
    val dot = 2.4.dp.toPx()
    // Rayas de largo cero con la punta redonda: puntos.
    val dots = PathEffect.dashPathEffect(floatArrayOf(0f, 7.dp.toPx()))
    onDrawBehind {
        val y = size.height - dot / 2
        drawLine(
            color = color,
            start = Offset(dot / 2, y),
            end = Offset(size.width, y),
            strokeWidth = dot,
            cap = StrokeCap.Round,
            pathEffect = dots
        )
    }
}
