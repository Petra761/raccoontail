package app.raccoontail.ui.components

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertTextEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es")
@RunWith(RobolectricTestRunner::class)
class VolumeFieldTest {
    @get:Rule
    val compose = createComposeRule()

    private var volume by mutableStateOf("")

    @Test
    fun `el boton de quitar no baja de 0`() {
        show("1")

        repeat(3) { compose.onNodeWithContentDescription("Tomo anterior").performClick() }

        assertEquals("0", volume)
        compose.onNodeWithContentDescription("Tomo").assertTextEquals("0")
    }

    @Test
    fun `sin tomo, el boton de agregar empieza en 1`() {
        show("")

        compose.onNodeWithContentDescription("Tomo siguiente").performClick()

        assertEquals("1", volume)
    }

    @Test
    fun `lo que no es un numero se explica debajo y en el propio campo`() {
        show("4")
        compose.onNodeWithText("Déjalo vacío si el libro no tiene tomos").assertIsDisplayed()

        compose.onNodeWithContentDescription("Tomo").performTextReplacement("cuatro")

        val error = "Escribe solo un número, como 4 o 4.5"
        compose.onNodeWithText(error).assertIsDisplayed()
        compose
            .onNodeWithContentDescription("Tomo")
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, error))
    }

    @Test
    fun `con varios libros, cada campo dice de cual es`() {
        show("4", book = "haru_04.epub")

        compose.onNodeWithContentDescription("Tomo, haru_04.epub").assertIsDisplayed()
        compose.onNodeWithContentDescription("Tomo siguiente, haru_04.epub").performClick()

        assertEquals("5", volume)
    }

    private fun show(start: String, book: String? = null) {
        volume = start
        compose.setContent {
            RaccoonTailTheme {
                Column {
                    VolumeField(volume, onChange = { volume = it }, book = book)
                    VolumeHelp(listOf(volume))
                }
            }
        }
    }
}
