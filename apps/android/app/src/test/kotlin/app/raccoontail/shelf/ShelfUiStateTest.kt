package app.raccoontail.shelf

import app.raccoontail.data.series.ShelfSettings
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfOrder
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfUiStateTest {
    private val reading = series("B", ReadingStatus.READING, ReadingStatus.PENDING)
    private val pending = series("A", ReadingStatus.PENDING)

    @Test
    fun `los filtros no quitan nada de Continua leyendo`() {
        val state = state(ShelfFilters(statuses = setOf(ReadingStatus.PENDING)))

        assertEquals(listOf(reading), state.cards.map { it.series })
        assertEquals(listOf(pending), state.series)
    }

    @Test
    fun `un estante sin series no se confunde con un filtro sin resultados`() {
        val nothingFound = state(ShelfFilters(onlyFavorites = true))

        assertTrue(nothingFound.series.isEmpty())
        assertFalse(nothingFound.isEmpty)
        assertTrue(shelfUiState(emptyList(), ShelfSettings(), ShelfFilters()).isEmpty)
    }

    @Test
    fun `las series van en el orden elegido`() {
        val settings = ShelfSettings(order = ShelfOrder.TITLE)

        assertEquals(
            listOf(pending, reading),
            shelfUiState(listOf(reading, pending), settings, ShelfFilters()).series
        )
    }

    private fun state(filters: ShelfFilters) =
        shelfUiState(listOf(reading, pending), ShelfSettings(), filters)

    private fun series(title: String, vararg statuses: ReadingStatus) = ShelfSeries(
        id = title.hashCode().toLong(),
        title = title,
        otherTitles = emptyList(),
        kind = SeriesKind.LIGHT_NOVEL,
        volumes =
            statuses.mapIndexed { index, status ->
                ShelfVolume(index.toLong(), index + 1.0, emptyList(), status = status)
            }
    )
}
