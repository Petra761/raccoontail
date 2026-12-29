package app.raccoontail.shelf

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.series.ShelfView
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfSeries

/** Las series repartidas como las pide cada vista. */
class ShelfParts(shelf: ShelfUiState) {
    private val separatesStandalone = shelf.settings.view == ShelfView.BY_SERIES

    /** Una por fila, en las vistas por serie y de lista. */
    val series: List<ShelfSeries> =
        if (separatesStandalone) shelf.series.filter { !it.isStandalone } else shelf.series

    /** Todas, de tres en tres, para las cuadrículas. */
    val gridRows: List<List<ShelfSeries>> = shelf.series.chunked(GRID_COLUMNS)

    /** Los libros sueltos, que en la vista por serie van aparte y al final. */
    val standaloneRows: List<List<ShelfSeries>> =
        if (separatesStandalone) {
            shelf.series.filter { it.isStandalone }.chunked(GRID_COLUMNS)
        } else {
            emptyList()
        }
}

/** "Continúa leyendo" y el estante, dentro de la lista de la pantalla principal. */
fun LazyListScope.shelfSection(
    shelf: ShelfUiState,
    parts: ShelfParts,
    availableWidth: Dp,
    actions: ShelfActions,
    onFilters: (ShelfFilters) -> Unit,
    onViewClick: () -> Unit,
    onFilterClick: () -> Unit
) {
    val showSpines = shelf.settings.showSpines
    if (shelf.cards.isNotEmpty()) {
        item(key = "cards", contentType = "cards") {
            Column {
                SectionTitle(
                    text = stringResource(R.string.main_continue_reading),
                    modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp)
                )
                ReadingCards(shelf.cards, availableWidth, showSpines, actions)
            }
        }
    }
    item(key = "title", contentType = "title") {
        ShelfTitle(shelf.isEmpty, onViewClick, onFilterClick)
    }
    if (shelf.isEmpty) {
        item(key = "empty", contentType = "empty") {
            ShelfMessage(stringResource(R.string.main_shelf_empty))
        }
        return
    }
    if (!shelf.filters.isEmpty) {
        item(key = "filters", contentType = "filters") { ActiveFilters(shelf.filters, onFilters) }
    }
    if (shelf.series.isEmpty()) {
        item(key = "nothing", contentType = "nothing") {
            NothingFound(onClear = { onFilters(ShelfFilters()) })
        }
    }
    when (shelf.settings.view) {
        ShelfView.BY_SERIES -> {
            shelfRows(parts.series, availableWidth, showSpines, actions)
            if (parts.standaloneRows.isNotEmpty()) {
                item(key = "standalone", contentType = "standalone") {
                    SectionTitle(
                        text = stringResource(R.string.shelf_standalone),
                        modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp)
                    )
                }
                shelfGrid(parts.standaloneRows, actions)
            }
        }

        ShelfView.GRID -> shelfGrid(parts.gridRows, actions)

        ShelfView.COVERS -> shelfCovers(parts.gridRows, actions)

        ShelfView.LIST -> shelfList(parts.series, actions)
    }
}

@Composable
private fun SectionTitle(text: String, modifier: Modifier = Modifier) {
    Text(
        text = text,
        // heading() deja que TalkBack salte de una sección a otra.
        modifier = modifier.semantics { heading() },
        style = SectionStyle
    )
}

/** "Tu estante", con los botones de vista y de filtros si hay algo que ver. */
@Composable
private fun ShelfTitle(isEmpty: Boolean, onViewClick: () -> Unit, onFilterClick: () -> Unit) {
    Row(
        modifier = Modifier.fillMaxWidth().padding(top = 16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        SectionTitle(
            text = stringResource(R.string.main_shelf),
            modifier = Modifier.weight(1f).padding(horizontal = ScreenMargin, vertical = 8.dp)
        )
        if (!isEmpty) {
            IconButton(onClick = onViewClick) {
                Icon(
                    painter = painterResource(R.drawable.ic_grid_view),
                    contentDescription = stringResource(R.string.shelf_view_and_order)
                )
            }
            IconButton(onClick = onFilterClick, modifier = Modifier.padding(end = 4.dp)) {
                Icon(
                    painter = painterResource(R.drawable.ic_filter_list),
                    contentDescription = stringResource(R.string.shelf_filter)
                )
            }
        }
    }
}

@Composable
private fun ShelfMessage(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(horizontal = ScreenMargin, vertical = 8.dp),
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun NothingFound(onClear: () -> Unit) {
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 32.dp, vertical = 24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = stringResource(R.string.shelf_nothing_found),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        TextButton(onClick = onClear) { Text(stringResource(R.string.filter_clear)) }
    }
}
