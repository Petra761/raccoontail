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
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.InputChip
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.RadioButton
import androidx.compose.material3.SheetValue
import androidx.compose.material3.Switch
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
import app.raccoontail.design.theme.SectionStyle
import app.raccoontail.domain.KindFilter
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfOrder

internal val SheetMargin = 24.dp

/** Hoja "Ver el estante": vista, lomos y orden. Se aplica al momento. */
@Composable
fun ShelfViewSheet(
    settings: ShelfSettings,
    onView: (ShelfView) -> Unit,
    onOrder: (ShelfOrder) -> Unit,
    onShowSpines: (Boolean) -> Unit,
    onDismiss: () -> Unit
) {
    ShelfSheet(stringResource(R.string.shelf_view_title), onDismiss) {
        Column(Modifier.selectableGroup()) {
            for (view in ShelfView.entries) {
                SheetChoice(viewName(view), view == settings.view, onClick = { onView(view) })
            }
        }
        // Las demás vistas nunca llevan lomos.
        if (settings.view == ShelfView.BY_SERIES) {
            Row(
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .toggleable(settings.showSpines, role = Role.Switch) { onShowSpines(it) }
                        .heightIn(min = 56.dp)
                        .padding(horizontal = SheetMargin),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(stringResource(R.string.shelf_show_spines), Modifier.weight(1f))
                Switch(checked = settings.showSpines, onCheckedChange = null)
            }
        }
        GroupTitle(stringResource(R.string.shelf_order))
        Column(Modifier.selectableGroup()) {
            for (order in ShelfOrder.entries) {
                SheetChoice(orderName(order), order == settings.order, onClick = { onOrder(order) })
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
    ShelfSheet(stringResource(R.string.shelf_filters_title), onDismiss) {
        FilterGroup {
            FilterChip(
                selected = filters.onlyFavorites,
                onClick = { onFilters(filters.copy(onlyFavorites = !filters.onlyFavorites)) },
                label = { Text(stringResource(R.string.filter_favorites)) },
                leadingIcon = checkIcon(filters.onlyFavorites)
            )
        }
        GroupTitle(stringResource(R.string.edit_kind))
        FilterGroup {
            for (kind in KindFilter.entries) {
                val selected = kind in filters.kinds
                FilterChip(
                    selected = selected,
                    onClick = { onFilters(filters.toggle(kind)) },
                    label = { Text(kindFilterName(kind)) },
                    leadingIcon = checkIcon(selected)
                )
            }
        }
        GroupTitle(stringResource(R.string.filter_status))
        FilterGroup {
            for (status in ReadingStatus.entries) {
                val selected = status in filters.statuses
                FilterChip(
                    selected = selected,
                    onClick = { onFilters(filters.toggle(status)) },
                    label = { Text(statusName(status)) },
                    leadingIcon = checkIcon(selected)
                )
            }
        }
        FlowRow(
            modifier = Modifier.fillMaxWidth().padding(horizontal = SheetMargin, vertical = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            OutlinedButton(
                onClick = { onFilters(ShelfFilters()) },
                modifier = Modifier.weight(1f),
                enabled = !filters.isEmpty
            ) {
                Text(stringResource(R.string.filter_clear))
            }
            Button(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                Text(pluralStringResource(R.plurals.filter_show, seriesCount, seriesCount))
            }
        }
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
            ActiveFilter(stringResource(R.string.filter_favorites)) {
                onFilters(filters.copy(onlyFavorites = false))
            }
        }
        for (kind in filters.kinds) {
            ActiveFilter(kindFilterName(kind)) { onFilters(filters.toggle(kind)) }
        }
        for (status in filters.statuses) {
            ActiveFilter(statusName(status)) { onFilters(filters.toggle(status)) }
        }
    }
}

@Composable
private fun ActiveFilter(name: String, onRemove: () -> Unit) {
    InputChip(
        selected = true,
        onClick = onRemove,
        label = { Text(name) },
        trailingIcon = {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.filter_remove),
                modifier = Modifier.size(18.dp)
            )
        }
    )
}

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

@Composable
private fun GroupTitle(text: String) {
    Text(
        text = text,
        modifier =
            Modifier
                .padding(horizontal = SheetMargin)
                .padding(top = 12.dp)
                .semantics { heading() },
        style = MaterialTheme.typography.titleSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant
    )
}

@Composable
private fun FilterGroup(content: @Composable () -> Unit) {
    FlowRow(
        modifier = Modifier.padding(horizontal = SheetMargin),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        content()
    }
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

/** La marca de los filtros puestos: no se distinguen solo por el color. */
private fun checkIcon(selected: Boolean): (@Composable () -> Unit)? = if (selected) {
    {
        Icon(
            painter = painterResource(R.drawable.ic_check),
            contentDescription = null,
            modifier = Modifier.size(18.dp)
        )
    }
} else {
    null
}

@Composable
private fun viewName(view: ShelfView) = stringResource(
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
