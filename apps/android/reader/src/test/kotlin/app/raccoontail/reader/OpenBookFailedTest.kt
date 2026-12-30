package app.raccoontail.reader

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.book.OpenBookError
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class OpenBookFailedTest {
    @get:Rule
    val compose = createComposeRule()

    private var returned = 0

    @Test
    fun `si el archivo ya no esta lo dice y deja volver`() =
        check(OpenBookError.UNREADABLE, "No se pudo leer el archivo.")

    @Test
    fun `si no es un EPUB lo dice y deja volver`() =
        check(OpenBookError.UNSUPPORTED, "Este archivo no es un EPUB o está dañado.")

    @Test
    fun `si esta protegido lo dice y deja volver`() =
        check(OpenBookError.PROTECTED, "Este libro tiene protección anticopia (DRM)")

    private fun check(error: OpenBookError, text: String) {
        compose.setContent { RaccoonTailTheme { OpenBookFailed(error, onBack = { returned++ }) } }
        compose.onNodeWithText(text, substring = true).assertExists()

        compose.onNodeWithText("Volver").performClick()

        assertEquals(1, returned)
    }
}
