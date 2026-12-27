package app.raccoontail.shelf

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.ui.components.ShelfBoard
import app.raccoontail.ui.components.Spine

/** Margen a los lados de la pantalla. */
internal val ScreenMargin = 16.dp

private val MinTouchHeight = 48.dp
private val BoardPadding = 8.dp
private val SpineHeight = 90.dp
private val CoverHeight = 93.dp

/** La vista por serie: una repisa por cada una. */
internal fun LazyListScope.shelfRows(
    series: List<ShelfSeries>,
    availableWidth: Dp,
    showSpines: Boolean,
    actions: ShelfActions
) {
    items(series, key = { it.id }, contentType = { "row" }) {
        SeriesRow(it, availableWidth, showSpines, actions)
    }
}

@Composable
private fun SeriesRow(
    series: ShelfSeries,
    availableWidth: Dp,
    showSpines: Boolean,
    actions: ShelfActions
) {
    val row =
        remember(series, availableWidth, showSpines) {
            shelfRow(series, (availableWidth - BoardPadding * 2).value.toInt(), showSpines)
        }
    Column(Modifier.padding(horizontal = ScreenMargin).padding(bottom = 16.dp)) {
        SeriesName(series, onClick = { actions.onSeries(series.id) })
        Row(
            modifier = Modifier.padding(horizontal = BoardPadding).padding(top = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(ROW_GAP.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            if (row.spines.isNotEmpty()) {
                ReadSpines(series, row, onClick = { actions.onSeries(series.id) })
            }
            for (volume in row.covers) {
                ShelfCover(
                    series = series,
                    volume = volume,
                    actions = actions,
                    modifier = Modifier.width(ROW_COVER_WIDTH.dp),
                    mark = CoverMark.BAND
                )
            }
            if (row.hiddenCount > 0) {
                HiddenVolumes(row.hiddenCount, onClick = { actions.onSeries(series.id) })
            }
        }
        ShelfBoard()
    }
}

/** El nombre de la serie. Tocarlo abre su ficha. */
@Composable
private fun SeriesName(series: ShelfSeries, onClick: () -> Unit) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = MinTouchHeight)
                .padding(vertical = 4.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Text(
                    text = series.title,
                    modifier = Modifier.weight(1f, fill = false),
                    style = WorkTitleStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (series.isFavorite) FavoriteMark(Modifier.padding(start = 6.dp))
            }
            series.secondTitle?.let {
                Text(
                    text = it,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            tint = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
internal fun FavoriteMark(modifier: Modifier = Modifier) {
    Icon(
        painter = painterResource(R.drawable.ic_favorite),
        contentDescription = stringResource(R.string.series_favorite),
        modifier = modifier.size(16.dp),
        tint = MaterialTheme.colorScheme.primary
    )
}

/** Los tomos leídos, de lomo. Se tocan todos juntos: uno solo es muy estrecho para el dedo. */
@Composable
private fun ReadSpines(series: ShelfSeries, row: ShelfRow, onClick: () -> Unit) {
    val count = series.finishedCount
    val description = pluralStringResource(R.plurals.shelf_read_volumes, count, count)
    Row(
        modifier =
            Modifier
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        horizontalArrangement = Arrangement.spacedBy(ROW_SPINE_GAP.dp),
        verticalAlignment = Alignment.Bottom
    ) {
        for (volume in row.spines) {
            Spine(
                color = volume.spineColor,
                number = shortNumber(volume),
                modifier = Modifier.width(row.spineWidth.dp).height(SpineHeight)
            )
        }
    }
}

/** "+4": los tomos que no caben. */
@Composable
private fun HiddenVolumes(count: Int, onClick: () -> Unit) {
    val description = pluralStringResource(R.plurals.shelf_hidden_volumes, count, count)
    Box(
        modifier =
            Modifier
                .size(ROW_MORE_WIDTH.dp, CoverHeight)
                .clickable(role = Role.Button, onClick = onClick)
                .semantics { contentDescription = description },
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.shelf_hidden, count),
            modifier = Modifier.clearAndSetSemantics {},
            color = MaterialTheme.colorScheme.primary,
            // "+12" con la letra grande no cabría.
            autoSize = TextAutoSize.StepBased(minFontSize = 10.sp, maxFontSize = 16.sp),
            fontWeight = FontWeight.Medium,
            maxLines = 1
        )
    }
}
