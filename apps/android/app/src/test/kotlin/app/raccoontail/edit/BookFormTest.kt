package app.raccoontail.edit

import app.raccoontail.data.review.BookCorrection
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BookFormTest {
    private val locale = Locale.forLanguageTag("es-MX")

    @Test
    fun `empieza con lo que propone la app`() {
        assertEquals(
            BookForm("Overlord", SeriesKind.LIGHT_NOVEL, author = "Maruyama", volume = "4.5"),
            bookForm(listOf(book(volumeNumber = 4.5, author = "Maruyama")), locale)
        )
    }

    @Test
    fun `sin autor ni tomo deja esos campos vacios`() {
        val form = bookForm(listOf(book(volumeNumber = null)), locale)

        assertEquals("" to "", form.author to form.volume)
        assertTrue(form.canSave)
    }

    @Test
    fun `hace falta un titulo y un tomo que se entienda`() {
        val form = bookForm(listOf(book()), locale)

        assertFalse(form.copy(title = "  ").canSave)
        assertFalse(form.copy(volume = "uno").canSave)
        assertTrue(form.copy(volume = "").canSave)
    }

    @Test
    fun `los botones cambian el tomo de uno en uno`() {
        val form = bookForm(listOf(book(volumeNumber = 1.0)), locale)

        assertEquals("2", form.moveVolume(1, locale).volume)
        assertEquals("0", form.moveVolume(-1, locale).volume)
        assertEquals("0", form.moveVolume(-1, locale).moveVolume(-1, locale).volume)
        assertEquals("5.5", form.copy(volume = "4.5").moveVolume(1, locale).volume)
        assertEquals("1", form.copy(volume = "").moveVolume(1, locale).volume)
    }

    @Test
    fun `guarda los datos sin espacios de sobra`() {
        val form = BookForm(" Overlord ", SeriesKind.OTHER, author = "  ", volume = "2")

        assertEquals(BookCorrection("Overlord", SeriesKind.OTHER, author = null), form.correction)
    }

    private fun book(volumeNumber: Double? = 1.0, author: String? = null) = PendingBook(
        fileId = 1,
        uri = "content://1",
        fileName = "1.epub",
        title = "Overlord",
        volumeNumber = volumeNumber,
        kind = SeriesKind.LIGHT_NOVEL,
        author = author
    )
}
