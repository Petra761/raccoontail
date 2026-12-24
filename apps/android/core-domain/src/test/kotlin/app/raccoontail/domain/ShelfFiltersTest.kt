package app.raccoontail.domain

import app.raccoontail.domain.ReadingStatus.FINISHED
import app.raccoontail.domain.ReadingStatus.PENDING
import app.raccoontail.domain.ReadingStatus.READING
import org.junit.Assert.assertEquals
import org.junit.Test

class ShelfFiltersTest {
    @Test
    fun `los filtros de un mismo grupo se suman y los de grupos distintos se cruzan`() {
        val reading = series(volume(1.0, READING), id = 1, isFavorite = true)
        val finished = series(volume(1.0, FINISHED), id = 2)
        val pending = series(volume(1.0), id = 3, isFavorite = true)
        val all = listOf(reading, finished, pending)

        val started = ShelfFilters(statuses = setOf(READING, FINISHED))
        assertEquals(setOf(1L, 2L), all.idsWith(started))
        assertEquals(setOf(1L), all.idsWith(started.copy(onlyFavorites = true)))
        assertEquals(
            emptySet<Long>(),
            all.idsWith(ShelfFilters(kinds = setOf(KindFilter.OTHER), statuses = setOf(PENDING)))
        )
    }

    @Test
    fun `un manga aparece con los otros`() {
        val novel = series(volume(1.0), id = 1)
        val manga = series(volume(1.0), id = 2, kind = SeriesKind.MANGA)
        val other = series(volume(null), id = 3, kind = SeriesKind.OTHER)
        val all = listOf(novel, manga, other)

        assertEquals(setOf(2L, 3L), all.idsWith(ShelfFilters(kinds = setOf(KindFilter.OTHER))))
        assertEquals(setOf(1L), all.idsWith(ShelfFilters(kinds = setOf(KindFilter.LIGHT_NOVEL))))
    }

    @Test
    fun `por actividad va primero lo leido o agregado mas tarde`() {
        val read = series(volume(1.0, READING, readAt = 20, addedAt = 1), id = 1)
        val added = series(volume(1.0, addedAt = 30), id = 2)
        val old = series(volume(1.0, addedAt = 5), id = 3)

        val arranged = listOf(old, read, added).arranged(ShelfOrder.LAST_ACTIVITY, ShelfFilters())

        assertEquals(listOf(2L, 1L, 3L), arranged.map { it.id })
    }

    @Test
    fun `por titulo no cuentan mayusculas ni tildes`() {
        val all =
            listOf(
                series(volume(1.0), id = 1, title = "Zero"),
                series(volume(1.0), id = 2, title = "Élite"),
                series(volume(1.0), id = 3, title = "ascendance"),
                series(volume(1.0), id = 4, title = "Fate")
            )

        val arranged = all.arranged(ShelfOrder.TITLE, ShelfFilters())

        assertEquals(listOf(3L, 2L, 4L, 1L), arranged.map { it.id })
    }

    private fun List<ShelfSeries>.idsWith(filters: ShelfFilters) =
        arranged(ShelfOrder.TITLE, filters).map { it.id }.toSet()
}
