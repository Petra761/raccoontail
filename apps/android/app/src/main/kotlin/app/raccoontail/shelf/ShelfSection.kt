package app.raccoontail.shelf

import androidx.annotation.DrawableRes
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyListScope
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.data.series.ShelfView
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LinkButton
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.TabShape
import app.raccoontail.design.emptySpot
import app.raccoontail.design.theme.DisplayFont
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
        ShelfTitle(shelf, onViewClick, onFilterClick)
    }
    if (shelf.isEmpty) {
        item(key = "empty", contentType = "empty") {
            EmptyShelf(stringResource(R.string.main_shelf_empty))
        }
        return
    }
    if (!shelf.filters.isEmpty) {
        item(key = "filters", contentType = "filters") { ActiveFilters(shelf.filters, onFilters) }
    }
    if (shelf.series.isEmpty()) {
        item(key = "nothing", contentType = "nothing") {
            EmptyShelf(stringResource(R.string.shelf_nothing_found)) {
                LinkButton(
                    text = stringResource(R.string.filter_clear),
                    onClick = { onFilters(ShelfFilters()) }
                )
            }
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

/** "Tu estante" y, si hay algo que ver, las solapas de la vista y de los filtros. */
@Composable
private fun ShelfTitle(shelf: ShelfUiState, onViewClick: () -> Unit, onFilterClick: () -> Unit) {
    val lineColor = LocalBookColors.current.mark
    FlowRow(
        modifier =
            Modifier
                .fillMaxWidth()
                .padding(top = 22.dp, bottom = 6.dp)
                .drawBehind {
                    val line = Size(size.width, 3.dp.toPx())
                    drawRect(lineColor, Offset(0f, size.height - line.height), line)
                }.padding(start = ScreenMargin, end = 12.dp, bottom = 3.dp),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalArrangement = Arrangement.Bottom
    ) {
        SectionTitle(
            text = stringResource(R.string.main_shelf),
            modifier = Modifier.align(Alignment.Bottom).padding(bottom = 10.dp)
        )
        if (!shelf.isEmpty) {
            // Con la letra grande bajan a otra línea, pegadas a la derecha.
            Row(
                modifier = Modifier.weight(1f).align(Alignment.Bottom),
                horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.End)
            ) {
                ViewTab(shelf.settings.view, onViewClick)
                FilterTab(shelf.filters.count, onFilterClick)
            }
        }
    }
}

@Composable
private fun ViewTab(view: ShelfView, onClick: () -> Unit) {
    val name = viewName(view)
    ShelfTab(
        icon =
            when (view) {
                ShelfView.BY_SERIES -> R.drawable.ic_series_view
                ShelfView.GRID -> R.drawable.ic_grid_view
                ShelfView.COVERS -> R.drawable.ic_covers_view
                ShelfView.LIST -> R.drawable.ic_list
            },
        text = name,
        description = stringResource(R.string.shelf_view_and_order, name),
        onClick = onClick
    )
}

/** @param count cuántos filtros hay puestos. */
@Composable
private fun FilterTab(count: Int, onClick: () -> Unit) {
    val name = stringResource(R.string.shelf_filter)
    ShelfTab(
        icon = R.drawable.ic_filter_list,
        text = name,
        description =
            if (count == 0) {
                name
            } else {
                pluralStringResource(R.plurals.shelf_filter_count, count, count)
            },
        onClick = onClick
    ) {
        if (count > 0) {
            val colors = LocalBookColors.current
            Text(
                text = "$count",
                modifier =
                    Modifier
                        .background(colors.main, RoundedCornerShape(2.dp))
                        .widthIn(min = 20.dp)
                        .padding(horizontal = 5.dp),
                color = colors.onMain,
                textAlign = TextAlign.Center,
                fontFamily = DisplayFont,
                fontSize = 12.sp,
                lineHeight = 18.sp
            )
        }
    }
}

/** Una solapa apoyada en la línea del título. */
@Composable
private fun ShelfTab(
    @DrawableRes icon: Int,
    text: String,
    description: String,
    onClick: () -> Unit,
    after: @Composable () -> Unit = {}
) {
    Row(
        modifier =
            Modifier
                .clip(TabShape)
                .background(LocalBookColors.current.paper)
                .clickable(role = Role.Button, onClick = onClick)
                .clearAndSetSemantics {
                    contentDescription = description
                    role = Role.Button
                    onClick {
                        onClick()
                        true
                    }
                }.heightIn(min = 48.dp)
                .padding(start = 7.dp, end = 9.dp),
        horizontalArrangement = Arrangement.spacedBy(5.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(icon), contentDescription = null, modifier = Modifier.size(22.dp))
        Text(text, style = LabelStyle.copy(fontSize = 13.sp), maxLines = 1)
        after()
    }
}

/** El estante sin nada que enseñar: los huecos de tres libros y [text], que dice por qué. */
@Composable
private fun EmptyShelf(text: String, action: @Composable () -> Unit = {}) {
    val color = LocalBookColors.current.onBackgroundSoft
    Column(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 28.dp, vertical = 26.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.Bottom
        ) {
            for (height in listOf(78.dp, 88.dp, 70.dp)) {
                Spacer(Modifier.size(46.dp, height).emptySpot(color, width = 2.5.dp))
            }
        }
        ShelfBoard(Modifier.padding(horizontal = 32.dp))
        Text(
            text = text,
            modifier = Modifier.padding(top = 18.dp),
            color = color,
            textAlign = TextAlign.Center
        )
        action()
    }
}
