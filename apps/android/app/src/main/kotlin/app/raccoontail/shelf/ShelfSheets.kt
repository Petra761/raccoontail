package app.raccoontail.shelf

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Text
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.series.ShelfSettings
import app.raccoontail.data.series.ShelfView
import app.raccoontail.design.BookSwitch
import app.raccoontail.design.CardRows
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.OptionButton
import app.raccoontail.design.OptionCard
import app.raccoontail.design.OptionRows
import app.raccoontail.design.PaperTag
import app.raccoontail.design.TabAction
import app.raccoontail.design.TabSheet
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.domain.KindFilter
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfOrder

internal val SheetMargin = 24.dp

/** Hoja "Ver el estante": vista, lomos y orden. Se aplica al momento y se ve detrás. */
@Composable
fun ShelfViewSheet(
    settings: ShelfSettings,
    onView: (ShelfView) -> Unit,
    onOrder: (ShelfOrder) -> Unit,
    onShowSpines: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    val title = stringResource(R.string.shelf_view_title)
    TabSheet(title, onDismiss, dimsBehind = false) {
        OptionRows(title, ShelfView.entries, settings.view) { view, itemModifier, bandOffset ->
            OptionCard(
                label = viewName(view),
                selected = view == settings.view,
                onClick = { onView(view) },
                modifier = itemModifier,
                bandOffset = bandOffset
            ) {
                ViewSample(view)
            }
        }
        // Las demás vistas nunca llevan lomos.
        if (settings.view == ShelfView.BY_SERIES) {
            BookSwitch(
                text = stringResource(R.string.shelf_show_spines),
                checked = settings.showSpines,
                onCheckedChange = onShowSpines,
                modifier = Modifier.padding(top = 12.dp)
            )
        }
        val orderTitle = stringResource(R.string.shelf_order)
        GroupTitle(orderTitle)
        OptionRows(
            name = orderTitle,
            options = ShelfOrder.entries,
            chosen = settings.order,
            perRowLarge = 1
        ) { order, itemModifier, bandOffset ->
            OptionButton(
                label = orderName(order),
                selected = order == settings.order,
                onClick = { onOrder(order) },
                modifier = itemModifier,
                bandOffset = bandOffset
            ) {
                OrderSample(order)
            }
        }
    }
}

/** Hoja de filtros. Se aplican al momento; el botón dice cuántas series quedan. */
@Composable
fun ShelfFiltersSheet(
    filters: ShelfFilters,
    seriesCount: Int,
    onFilters: (ShelfFilters) -> Unit,
    onDismiss: () -> Unit
) {
    val clear: @Composable () -> Unit = {
        TabAction(stringResource(R.string.filter_clear), onClick = { onFilters(ShelfFilters()) })
    }
    TabSheet(
        title = stringResource(R.string.shelf_filters_title),
        onDismiss = onDismiss,
        dimsBehind = false,
        action = clear.takeUnless { filters.isEmpty }
    ) {
        BookSwitch(
            text = stringResource(R.string.filter_favorites),
            checked = filters.onlyFavorites,
            onCheckedChange = { onFilters(filters.copy(onlyFavorites = it)) },
            icon = {
                Icon(
                    painter = painterResource(R.drawable.ic_favorite),
                    contentDescription = null,
                    modifier = Modifier.size(18.dp),
                    tint = LocalBookColors.current.mark
                )
            }
        )
        GroupTitle(stringResource(R.string.edit_kind))
        CardRows(KindFilter.entries, perRowLarge = 1) { kind, itemModifier ->
            OptionButton(
                label = kindFilterName(kind),
                selected = kind in filters.kinds,
                onClick = { onFilters(filters.toggle(kind)) },
                modifier = itemModifier,
                isMultiple = true
            )
        }
        GroupTitle(stringResource(R.string.filter_status))
        CardRows(ReadingStatus.entries) { status, itemModifier ->
            OptionCard(
                label = statusName(status),
                selected = status in filters.statuses,
                onClick = { onFilters(filters.toggle(status)) },
                modifier = itemModifier,
                isMultiple = true
            ) {
                StatusSample(status)
            }
        }
        ObiButton(
            text = pluralStringResource(R.plurals.filter_show, seriesCount, seriesCount),
            onClick = onDismiss,
            modifier = Modifier.fillMaxWidth().padding(top = 12.dp)
        )
    }
}

/** Los filtros puestos, encima del estante. Tocar uno lo quita. */
@Composable
fun ActiveFilters(filters: ShelfFilters, onFilters: (ShelfFilters) -> Unit) {
    FlowRow(
        modifier = Modifier.fillMaxWidth().padding(horizontal = ScreenMargin),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        if (filters.onlyFavorites) {
            PaperTag(
                text = stringResource(R.string.filter_favorites),
                onRemove = { onFilters(filters.copy(onlyFavorites = false)) }
            )
        }
        for (kind in filters.kinds) {
            PaperTag(kindFilterName(kind), onRemove = { onFilters(filters.toggle(kind)) })
        }
        for (status in filters.statuses) {
            PaperTag(statusName(status), onRemove = { onFilters(filters.toggle(status)) })
        }
    }
}

/** Cuántos filtros hay puestos. */
internal val ShelfFilters.count: Int
    get() = (if (onlyFavorites) 1 else 0) + kinds.size + statuses.size

private fun ShelfFilters.toggle(kind: KindFilter) =
    copy(kinds = if (kind in kinds) kinds - kind else kinds + kind)

private fun ShelfFilters.toggle(status: ReadingStatus) =
    copy(statuses = if (status in statuses) statuses - status else statuses + status)

/** Una hoja que sube desde abajo. Con letra grande se desplaza por dentro. */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun ShelfSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    ModalBottomSheet(
        onDismissRequest = onDismiss,
        sheetState =
            rememberBottomSheetState(
                initialValue = SheetValue.Hidden,
                // Sin parada a media altura: se vería cortada.
                enabledValues = setOf(SheetValue.Hidden, SheetValue.Expanded)
            )
    ) {
        Column(Modifier.verticalScroll(rememberScrollState()).padding(bottom = 8.dp)) {
            Text(
                text = title,
                modifier =
                    Modifier
                        .padding(horizontal = SheetMargin)
                        .padding(bottom = 8.dp)
                        .semantics { heading() },
                style = SectionStyle
            )
            content()
        }
    }
}

/** El nombre de un grupo de opciones de una hoja. */
@Composable
internal fun GroupTitle(text: String) {
    Text(
        text = text,
        modifier = Modifier.padding(top = 14.dp, bottom = 6.dp).semantics { heading() },
        style = LabelStyle,
        color = LocalBookColors.current.onPaperSoft
    )
}

/** Una opción de una hoja, de las que solo se elige una. */
@Composable
internal fun SheetChoice(
    name: String,
    selected: Boolean,
    onClick: () -> Unit,
    detail: String? = null
) {
    Row(
        modifier =
            Modifier
                .fillMaxWidth()
                .selectable(selected, role = Role.RadioButton, onClick = onClick)
                .heightIn(min = 48.dp)
                .padding(horizontal = SheetMargin),
        horizontalArrangement = Arrangement.spacedBy(16.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        RadioButton(selected = selected, onClick = null)
        Text(name, Modifier.weight(1f))
        if (detail != null) {
            Text(
                text = detail,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
internal fun viewName(view: ShelfView) = stringResource(
    when (view) {
        ShelfView.BY_SERIES -> R.string.shelf_view_by_series
        ShelfView.GRID -> R.string.shelf_view_grid
        ShelfView.COVERS -> R.string.shelf_view_covers
        ShelfView.LIST -> R.string.shelf_view_list
    }
)

@Composable
private fun orderName(order: ShelfOrder) = stringResource(
    when (order) {
        ShelfOrder.LAST_ACTIVITY -> R.string.shelf_order_activity
        ShelfOrder.TITLE -> R.string.shelf_order_title
    }
)

@Composable
private fun kindFilterName(kind: KindFilter) = stringResource(
    when (kind) {
        KindFilter.LIGHT_NOVEL -> R.string.kind_light_novel
        KindFilter.OTHER -> R.string.kind_other
    }
)
