package app.raccoontail.series

import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Test

class HeaderVolumesTest {
    @Test
    fun `con lomos van dos tomos antes y los que quepan despues`() {
        val header = headerVolumes(series(reading = 5), width = 380, showSpines = true)

        assertEquals(listOf(3L, 4L), header.before.map { it.id })
        assertEquals(listOf(6L, 7L, 8L, 9L), header.after.map { it.id })
    }

    @Test
    fun `sin lomos van solo las portadas que siguen`() {
        val header = headerVolumes(series(reading = 5), width = 380, showSpines = false)

        assertEquals(emptyList<Long>(), header.before.map { it.id })
        assertEquals(listOf(6L, 7L), header.after.map { it.id })
    }

    @Test
    fun `en una pantalla estrecha no se sale nada`() {
        val header = headerVolumes(series(reading = 5), width = 210, showSpines = true)

        assertEquals(listOf(4L), header.before.map { it.id })
        assertEquals(emptyList<Long>(), header.after.map { it.id })
    }

    private fun series(reading: Int) = ShelfSeries(
        id = 1,
        title = "Serie",
        otherTitles = emptyList(),
        kind = SeriesKind.LIGHT_NOVEL,
        volumes =
            List(12) {
                val number = it + 1
                ShelfVolume(
                    id = number.toLong(),
                    number = number.toDouble(),
                    files = emptyList(),
                    status =
                        when {
                            number < reading -> ReadingStatus.FINISHED
                            number == reading -> ReadingStatus.READING
                            else -> ReadingStatus.PENDING
                        }
                )
            }
    )
}
