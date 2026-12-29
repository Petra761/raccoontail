package app.raccoontail.design

import androidx.compose.foundation.layout.Column
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertHeightIsAtLeast
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.unit.dp
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class PaperPiecesTest {
    @get:Rule
    val compose = createComposeRule()

    private fun show(content: @Composable () -> Unit) =
        compose.setContent { RaccoonTailTheme { Column { content() } } }

    @Test
    fun `el interruptor se anuncia con su nombre y cambia al tocarlo`() {
        var isOn by mutableStateOf(false)
        show { BookSwitch("Solo favoritos", isOn, onCheckedChange = { isOn = it }) }

        compose.onNodeWithText("Solo favoritos").assertIsOff().performClick()

        compose.onNodeWithText("Solo favoritos").assertIsOn()
    }

    @Test
    fun `el campo anuncia su nombre y su error`() {
        var title by mutableStateOf("")
        show { PaperField(title, { title = it }, label = "Título", error = "Escribe un título") }

        val field = compose.onNodeWithContentDescription("Título")
        field.assert(
            SemanticsMatcher.expectValue(SemanticsProperties.Error, "Escribe un título")
        )
        field.performTextInput("Siete paraguas")

        assertEquals("Siete paraguas", title)
    }

    @Test
    fun `el papelito entero quita su filtro`() {
        val removed = mutableListOf<String>()
        show {
            PaperTag("Leyendo", onRemove = { removed += "Leyendo" })
            PaperTag("Terminado", onRemove = { removed += "Terminado" })
        }

        compose
            .onNodeWithContentDescription("Quitar Terminado")
            .assertHeightIsAtLeast(48.dp)
            .performClick()

        assertEquals(listOf("Terminado"), removed)
    }

    @Test
    fun `la barra vuelve atras`() {
        var backs = 0
        show { BookBar(isScrolled = true, onBack = { backs++ }, title = { }) }

        compose.onNodeWithContentDescription("Volver").performClick()

        assertEquals(1, backs)
    }

    @Test
    fun `la faja de aviso se toca entera`() {
        var clicks = 0
        show { NoticeObi(NoticeKind.NEW_BOOKS, "3 libros nuevos", onClick = { clicks++ }) }

        compose.onNodeWithText("3 libros nuevos").assertHeightIsAtLeast(48.dp).performClick()

        assertEquals(1, clicks)
    }
}
