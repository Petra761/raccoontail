package app.raccoontail.shelf

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.raccoontail.domain.ShelfSeries

internal const val GRID_COLUMNS = 3

// Las cuadrículas son filas de la misma lista que el resto de la pantalla: así se desplaza
// entera. Reciben las series ya repartidas en filas de GRID_COLUMNS.

/** Una portada por serie, con su nombre y por dónde va. */
internal fun LazyListScope.shelfGrid(rows: List<List<ShelfSeries>>, actions: ShelfActions) {
    items(rows, key = { row -> row.first().id }, contentType = { "grid" }) { row ->
        GridRow(row, Modifier.padding(horizontal = ScreenMargin, vertical = 6.dp), gap = 8) {
            Column(Modifier.weight(1f)) {
                ShelfCover(
                    series = it,
                    volume = it.currentVolume,
                    actions = actions,
                    modifier = Modifier.fillMaxWidth(),
                    mark = CoverMark.PROGRESS_LINE
                )
                CoverCaption(it, onClick = { actions.onSeries(it.id) })
            }
        }
    }
}

/** Solo portadas, sin ningún texto. */
internal fun LazyListScope.shelfCovers(rows: List<List<ShelfSeries>>, actions: ShelfActions) {
    items(rows, key = { row -> row.first().id }, contentType = { "covers" }) { row ->
        GridRow(row, Modifier.padding(horizontal = 4.dp, vertical = 2.dp), gap = 4) {
            ShelfCover(it, it.currentVolume, actions, Modifier.weight(1f))
        }
    }
}

@Composable
private fun GridRow(
    row: List<ShelfSeries>,
    modifier: Modifier,
    gap: Int,
    cell: @Composable RowScope.(ShelfSeries) -> Unit
) {
    Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(gap.dp)) {
        for (series in row) cell(series)
        // En la última fila, los huecos: si no, sus portadas se verían más grandes.
        repeat(GRID_COLUMNS - row.size) { Spacer(Modifier.weight(1f)) }
    }
}

/** El nombre y el avance, debajo de la portada. Tocarlos abre la ficha. */
@Composable
private fun CoverCaption(series: ShelfSeries, onClick: () -> Unit) {
    Column(
        Modifier
            .fillMaxWidth()
            .clickable(role = Role.Button, onClick = onClick)
            .heightIn(min = 48.dp)
            .padding(top = 6.dp)
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                text = series.title,
                modifier = Modifier.weight(1f, fill = false),
                style = MaterialTheme.typography.bodySmall,
                fontWeight = FontWeight.Medium,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
            if (series.isFavorite) FavoriteMark(Modifier.padding(start = 4.dp))
        }
        Text(
            text = seriesProgress(series),
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}
