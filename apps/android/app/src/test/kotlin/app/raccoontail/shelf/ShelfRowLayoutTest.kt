package app.raccoontail.shelf

import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ReadingStatus.FINISHED
import app.raccoontail.domain.ReadingStatus.PENDING
import app.raccoontail.domain.ReadingStatus.READING
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Ancho útil de un celular corriente de 390 dp, sin los márgenes. */
private const val USUAL_WIDTH = 342

/** El de un celular estrecho, de 320 dp. */
private const val NARROW_WIDTH = 272

class ShelfRowLayoutTest {
    @Test
    fun `la fila muestra los leidos de lomo y despues las portadas`() {
        val row = shelfRow(series(8, finished = 1), USUAL_WIDTH, showSpines = true)

        assertEquals(listOf(1), row.spines.numbers())
        assertEquals(listOf(2, 3, 4), row.covers.numbers())
        assertEquals(4, row.hiddenCount)
    }

    @Test
    fun `sin lomos la fila empieza en el tomo actual`() {
        val row = shelfRow(series(8, finished = 1), USUAL_WIDTH, showSpines = false)

        assertEquals(emptyList<Int>(), row.spines.numbers())
        assertEquals(listOf(2, 3, 4, 5), row.covers.numbers())
        assertEquals(4, row.hiddenCount)
    }

    @Test
    fun `cinco tomos sin empezar caben enteros`() {
        val row = shelfRow(series(5, finished = 0, reading = false), USUAL_WIDTH, showSpines = true)

        assertEquals(listOf(1, 2, 3, 4, 5), row.covers.numbers())
        assertEquals(0, row.hiddenCount)
    }

    @Test
    fun `en un celular estrecho siempre caben el actual y el siguiente`() {
        val row = shelfRow(series(13, finished = 10), NARROW_WIDTH, showSpines = true)

        assertEquals(listOf(7, 8, 9, 10), row.spines.numbers())
        assertEquals(listOf(11, 12), row.covers.numbers())
        assertEquals(7, row.hiddenCount)
    }

    @Test
    fun `una serie terminada muestra sus ultimos diez lomos`() {
        val row = shelfRow(series(12, finished = 12), USUAL_WIDTH, showSpines = true)

        assertEquals((3..12).toList(), row.spines.numbers())
        assertEquals(emptyList<Int>(), row.covers.numbers())
        assertEquals(2, row.hiddenCount)
        // Los diez lomos y el "+2" caben a lo ancho.
        assertTrue(row.spines.size * (row.spineWidth + 2) + 7 + 44 <= USUAL_WIDTH)
    }

    @Test
    fun `una serie terminada sin lomos muestra sus ultimas portadas`() {
        val row = shelfRow(series(12, finished = 12), USUAL_WIDTH, showSpines = false)

        assertEquals(listOf(9, 10, 11, 12), row.covers.numbers())
        assertEquals(8, row.hiddenCount)
    }

    @Test
    fun `un tomo anterior sin leer no se ve de lomo`() {
        val volumes =
            listOf(volume(1, PENDING), volume(2, FINISHED), volume(3, READING), volume(4, PENDING))

        val row = shelfRow(seriesOf(volumes), USUAL_WIDTH, showSpines = true)

        assertEquals(listOf(2), row.spines.numbers())
        assertEquals(listOf(3, 4), row.covers.numbers())
        assertEquals(1, row.hiddenCount)
    }

    /** [count] tomos: los primeros terminados, uno en lectura y los demás pendientes. */
    private fun series(count: Int, finished: Int, reading: Boolean = true) = seriesOf(
        (1..count).map { number ->
            volume(
                number,
                when {
                    number <= finished -> FINISHED
                    number == finished + 1 && reading -> READING
                    else -> PENDING
                }
            )
        }
    )

    private fun volume(number: Int, status: ReadingStatus) =
        ShelfVolume(number.toLong(), number.toDouble(), files = emptyList(), status = status)

    private fun seriesOf(volumes: List<ShelfVolume>) =
        ShelfSeries(1, "Serie", emptyList(), volumes, SeriesKind.LIGHT_NOVEL)

    private fun List<ShelfVolume>.numbers() = map { it.number?.toInt() }
}
