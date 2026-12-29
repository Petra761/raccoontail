package app.raccoontail.reader

import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.domain.bookPalette
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.navigator.preferences.Theme
import org.readium.r2.shared.ExperimentalReadiumApi
import org.robolectric.RobolectricTestRunner

@OptIn(ExperimentalReadiumApi::class)
@RunWith(RobolectricTestRunner::class)
class ReaderPreferencesTest {
    private val palette = checkNotNull(bookPalette(0xB8436A, 0xF4B942, dark = false))

    @Test
    fun `cada cambio se ensena a su manera`() {
        val before = ReaderSettings()

        fun changeTo(settings: ReaderSettings) =
            settings.toEpubPreferences(palette).changeFrom(before.toEpubPreferences(palette))

        assertEquals(PageChange.MODE, changeTo(before.copy(scroll = true)))
        assertEquals(PageChange.PAPER, changeTo(before.copy(background = PageBackground.DARK)))
        assertEquals(PageChange.LETTER, changeTo(before.copy(font = ReaderFont.SANS)))
        // "Restablecer texto" cambia la letra y lo demás a la vez: manda la letra.
        assertEquals(
            PageChange.LETTER,
            changeTo(before.copy(font = ReaderFont.SANS, fontSize = 150))
        )
        assertEquals(PageChange.RULER, changeTo(before.copy(fontSize = 110)))
        assertEquals(PageChange.RULER, changeTo(before.copy(lineHeight = 1.6f)))
        assertNull(changeTo(before))
    }

    @Test
    fun `sin cambios se respeta el libro`() {
        val preferences = ReaderSettings().toEpubPreferences(palette)

        assertNull(preferences.fontFamily)
        assertNull(preferences.fontSize)
        assertNull(preferences.lineHeight)
        assertNull(preferences.pageMargins)
        assertNull(preferences.publisherStyles)
        assertEquals(false, preferences.scroll)
    }

    @Test
    fun `el interlineado necesita quitar los estilos del libro`() {
        val preferences = ReaderSettings(lineHeight = 1.5f).toEpubPreferences(palette)

        assertEquals(1.5, preferences.lineHeight)
        assertEquals(false, preferences.publisherStyles)
    }

    @Test
    fun `el tamano y los margenes son una proporcion`() {
        val preferences =
            ReaderSettings(fontSize = 120, margins = 75, scroll = true).toEpubPreferences(palette)

        assertEquals(1.2, preferences.fontSize)
        assertEquals(0.75, preferences.pageMargins)
        assertNull(preferences.publisherStyles)
        assertEquals(true, preferences.scroll)
    }

    @Test
    fun `cada letra tiene su familia`() {
        val families =
            ReaderFont.entries.map { font ->
                ReaderSettings(font = font).toEpubPreferences(palette).fontFamily?.name
            }

        assertEquals(listOf(null, "Noto Serif", "sans-serif", "Atkinson Hyperlegible"), families)
    }

    @Test
    fun `cada fondo pone su pagina y su texto`() {
        val expected =
            mapOf(
                PageBackground.LIGHT to (0xFFFFFF to 0x1B1C20),
                PageBackground.DARK to (0x121212 to 0xD9D9D9),
                PageBackground.TINTA to (0xE6ECF4 to 0x2B2F3E),
                PageBackground.VOLUME to (palette.page to palette.onPage)
            )

        for ((background, colors) in expected) {
            val preferences = ReaderSettings(background = background).toEpubPreferences(palette)
            assertEquals(background.name, colors.first, preferences.backgroundColor.rgb())
            assertEquals(background.name, colors.second, preferences.textColor.rgb())
        }
    }

    @Test
    fun `las paginas oscuras lo son tambien para los colores del libro`() {
        val dark = ReaderSettings(background = PageBackground.DARK).toEpubPreferences(palette)

        assertEquals(Theme.DARK, dark.theme)
        assertEquals(Theme.LIGHT, ReaderSettings().toEpubPreferences(palette).theme)
    }

    @Test
    fun `el fondo del tomo sin colores se ve claro`() {
        val settings = ReaderSettings(background = PageBackground.VOLUME)

        assertEquals(0xFFFFFF, settings.toEpubPreferences(null).backgroundColor.rgb())
    }

    @Test
    fun `los colores de las ilustraciones no se tocan nunca`() {
        for (background in PageBackground.entries) {
            val settings = ReaderSettings(background = background)
            assertNull(settings.toEpubPreferences(palette).imageFilter)
        }
    }

    @Test
    fun `cambiar el fondo no mueve el texto y lo demas si`() {
        val original = ReaderSettings().toEpubPreferences(palette)

        fun hasSameLayout(settings: ReaderSettings) =
            settings.toEpubPreferences(palette).hasSameLayoutAs(original)
        for (background in PageBackground.entries) {
            assertEquals(true, hasSameLayout(ReaderSettings(background = background)))
        }
        assertEquals(false, hasSameLayout(ReaderSettings(font = ReaderFont.SANS)))
        assertEquals(false, hasSameLayout(ReaderSettings(fontSize = 110)))
        assertEquals(false, hasSameLayout(ReaderSettings(lineHeight = 1.5f)))
        assertEquals(false, hasSameLayout(ReaderSettings(margins = 125)))
        assertEquals(false, hasSameLayout(ReaderSettings(scroll = true)))
    }

    private fun org.readium.r2.navigator.preferences.Color?.rgb(): Int? = this?.int?.and(0xFFFFFF)
}
