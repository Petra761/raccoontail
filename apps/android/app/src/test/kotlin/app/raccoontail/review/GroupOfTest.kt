package app.raccoontail.review

import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class GroupOfTest {
    @Test
    fun `la pantalla sigue al grupo aunque cambie de titulo`() {
        val renamed = group("Make Heroine", 1, 2)

        assertEquals(renamed, listOf(group("Overlord", 3), renamed).groupOf(listOf(1, 2)))
    }

    @Test
    fun `si un libro pasa a otro grupo se queda con la mayoria`() {
        val rest = group("Makeine", 2, 3)

        assertEquals(rest, listOf(group("Overlord", 1), rest).groupOf(listOf(1, 2, 3)))
    }

    @Test
    fun `cuando se aprueban todos ya no hay grupo`() {
        assertNull(listOf(group("Overlord", 3)).groupOf(listOf(1, 2)))
    }

    private fun group(title: String, vararg ids: Long) =
        ReviewEntry.SeriesGroup(title, seriesId = null, books = ids.map(::book))

    private fun book(id: Long) = PendingBook(
        fileId = id,
        uri = "content://$id",
        fileName = "$id.epub",
        title = "Título",
        volumeNumber = id.toDouble(),
        kind = SeriesKind.LIGHT_NOVEL
    )
}
