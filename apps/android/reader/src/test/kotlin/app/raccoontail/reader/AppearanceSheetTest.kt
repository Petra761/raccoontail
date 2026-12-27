package app.raccoontail.reader

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.BookPalette
import app.raccoontail.domain.bookPalette
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class AppearanceSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private var settings by mutableStateOf(ReaderSettings())

    @Test
    fun `restablecer solo aparece con el texto cambiado`() {
        show()
        compose.onNodeWithText("Restablecer texto").assertDoesNotExist()

        // El fondo no es del texto.
        compose.onNodeWithText("Oscuro").performClick().assertIsSelected()
        compose.onNodeWithText("Restablecer texto").assertDoesNotExist()

        compose.onNodeWithText("Serif").performClick().assertIsSelected()
        compose.onNodeWithContentDescription("Aumentar tamaño").performClick()
        assertEquals(
            ReaderSettings(ReaderFont.SERIF, 110, background = PageBackground.DARK),
            settings
        )

        compose.onNodeWithText("Restablecer texto").performClick()
        assertEquals(ReaderSettings(background = PageBackground.DARK), settings)
        compose.onNodeWithText("Restablecer texto").assertDoesNotExist()
    }

    @Test
    fun `el fondo del tomo solo se ofrece si la portada tiene colores`() {
        show(palette = null)

        compose.onNodeWithText("Tomo").assertDoesNotExist()
    }

    @Test
    fun `el fondo del tomo se elige como los demas`() {
        show(palette = bookPalette(0xB8436A, 0xF4B942, dark = false))

        compose.onNodeWithText("Tomo").performClick().assertIsSelected()

        assertEquals(PageBackground.VOLUME, settings.background)
    }

    @Test
    fun `sin colores en la portada se marca el fondo que se ve`() {
        settings = ReaderSettings(background = PageBackground.VOLUME)
        show(palette = null)

        compose.onNodeWithText("Claro").assertIsSelected()
    }

    @Test
    fun `se cambia entre paginas y cascada`() {
        show()
        compose.onNode(hasText("Paginado")).assertIsSelected()

        compose.onNodeWithText("Cascada").performClick().assertIsSelected()

        assertEquals(true, settings.scroll)
    }

    private fun show(palette: BookPalette? = null) = compose.setContent {
        RaccoonTailTheme {
            AppearanceSheet(
                settings = settings,
                palette = palette,
                onChange = { settings = it },
                onClose = {}
            )
        }
    }
}
