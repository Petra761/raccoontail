package app.raccoontail.identify

import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import java.util.Locale
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class IdentifyFormTest {
    private val locale = Locale.forLanguageTag("es-MX")
    private val work =
        CatalogWork(
            source = CatalogSource.ANILIST,
            externalId = "1",
            kind = SeriesKind.LIGHT_NOVEL,
            titles =
                listOf(
                    CatalogTitle("Youkoso Jitsuryoku", TitleType.ROMAJI),
                    CatalogTitle("Classroom of the Elite", TitleType.ENGLISH),
                    CatalogTitle("ようこそ実力", TitleType.NATIVE),
                    CatalogTitle("CLASSROOM OF THE ELITE!", TitleType.SYNONYM)
                )
        )

    @Test
    fun `el nombre principal es el romanizado si no se elige otro`() {
        assertEquals("Youkoso Jitsuryoku", form("COTE").title)
    }

    @Test
    fun `se puede elegir el nombre que traia el archivo`() {
        // Los que más ayudan a reconocerla van primero, y ninguno se repite.
        assertEquals(
            listOf("Youkoso Jitsuryoku", "Classroom of the Elite", "COTE", "ようこそ実力"),
            form("COTE").titles
        )
        assertEquals(3, form("classroom of the elite").titles.size)
    }

    @Test
    fun `al cambiar el nombre de una serie ya identificada empieza en el que tiene`() {
        assertEquals(
            "Classroom of the Elite",
            identifyForm(work, "Classroom of the Elite", emptyList(), locale, keepTitle = true)
                .title
        )
    }

    @Test
    fun `cada archivo conserva su tomo al identificar un grupo`() {
        val form = form("COTE", book(1, 4.0), book(2, 4.5), book(3, null))

        assertEquals(mapOf(1L to "4", 2L to "4.5", 3L to ""), form.volumes)
        assertEquals(mapOf(1L to 4.0, 2L to 4.5, 3L to null), form.volumeNumbers)
    }

    @Test
    fun `no se guarda con un tomo mal escrito`() {
        val form = form("COTE", book(1, 4.0), book(2, 4.5))

        assertTrue(form.canSave)
        assertFalse(form.withVolume(2, "uno").canSave)
        assertTrue(form.withVolume(2, "").canSave)
    }

    @Test
    fun `la portada del archivo va primero si trae una`() {
        assertEquals(CoverChoice.CATALOG, form("COTE").cover)
        assertEquals(
            CoverChoice.FILE,
            identifyForm(work, "COTE", emptyList(), locale, hasFileCover = true).cover
        )
    }

    private fun form(title: String, vararg books: PendingBook) =
        identifyForm(work, title, books.toList(), locale)

    private fun book(id: Long, volumeNumber: Double?) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "$id.epub",
        title = "COTE",
        volumeNumber = volumeNumber,
        kind = SeriesKind.LIGHT_NOVEL
    )
}
