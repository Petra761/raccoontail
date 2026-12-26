package app.raccoontail.shelf

import app.raccoontail.data.series.ShelfSettings
import app.raccoontail.data.series.ShelfView
import app.raccoontail.domain.ContinueReading
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfOrder
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.arranged
import app.raccoontail.domain.continueReading

/**
 * Lo que se ve del estante.
 *
 * @property cards las series en curso. No cambian con los filtros.
 * @property series las del estante, ya filtradas y en orden.
 * @property isEmpty no hay ninguna serie, ni siquiera sin filtros.
 */
data class ShelfUiState(
    val cards: List<ContinueReading>,
    val series: List<ShelfSeries>,
    val settings: ShelfSettings,
    val filters: ShelfFilters,
    val isEmpty: Boolean
)

fun shelfUiState(
    all: List<ShelfSeries>,
    settings: ShelfSettings,
    filters: ShelfFilters
): ShelfUiState = ShelfUiState(
    cards = continueReading(all),
    series = all.arranged(settings.order, filters),
    settings = settings,
    filters = filters,
    isEmpty = all.isEmpty()
)

/** Lo que se puede cambiar de cómo se ve el estante. */
class ShelfOptions(
    val onView: (ShelfView) -> Unit,
    val onOrder: (ShelfOrder) -> Unit,
    val onShowSpines: (Boolean) -> Unit,
    val onFilters: (ShelfFilters) -> Unit
)

/** Lo que se puede tocar en el estante. */
class ShelfActions(
    val onOpen: (ShelfSeries, ShelfVolume) -> Unit,
    val onMenu: (ShelfSeries, ShelfVolume) -> Unit,
    val onSeries: (seriesId: Long) -> Unit
)
