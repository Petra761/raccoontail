package app.raccoontail.player

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.text.TextLayoutResult
import app.raccoontail.data.series.BookLabel
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class MiniPlayerTest {
    @get:Rule
    val compose = createComposeRule()

    private val touched = mutableListOf<String>()
    private var state by mutableStateOf<MiniPlayerState?>(
        MiniPlayerState(
            bookUri = "",
            label = BookLabel("La estación de Minami", 2.0, volumeId = 7),
            loading = false,
            playing = true
        )
    )

    @Test
    fun `el boton dice lo que hara`() {
        show()
        compose.onNodeWithText("Tomo 2 · leyendo en voz alta").assertExists()
        compose.onNodeWithContentDescription("Pausar").performClick()

        state = state?.copy(playing = false)
        compose.onNodeWithText("Tomo 2 · en pausa").assertExists()
        compose.onNodeWithContentDescription("Seguir").performClick()

        assertEquals(listOf("pausa", "pausa"), touched)
    }

    @Test
    fun `preparando la voz se puede detener pero no pausar`() {
        state = state?.copy(loading = true)
        show()

        compose.onNodeWithText("Preparando la voz…").assertExists()
        compose.onNodeWithContentDescription("Seguir").assertIsNotEnabled()
        compose.onNodeWithContentDescription("Detener la voz").assertIsEnabled()
    }

    @Test
    fun `tocar el nombre abre el libro`() {
        show()

        compose.onNodeWithText("La estación de Minami").performClick()

        assertEquals(listOf("abrir"), touched)
    }

    @Test
    fun `un libro sin nombre se controla igual`() {
        state = state?.copy(label = null)
        show()

        compose.onNodeWithText("Leyendo en voz alta").assertExists()
        compose.onNodeWithContentDescription("Pausar").assertIsEnabled()
    }

    @Test
    fun `al detener la voz la barra baja y se va`() {
        show()
        compose.mainClock.autoAdvance = false

        state = null
        repeat(4) { frame() }
        // De camino aún se ve de qué libro era.
        compose.onNodeWithText("La estación de Minami").assertExists()

        repeat(30) { frame() }
        compose.onNodeWithText("La estación de Minami").assertDoesNotExist()
    }

    @Test
    @Config(fontScale = 2f)
    fun `con letra grande el estado cabe en dos lineas`() {
        show()

        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("Tomo 2 · leyendo en voz alta", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        assertTrue(layouts.single().lineCount <= 2)
        assertFalse(layouts.single().hasVisualOverflow)
    }

    private fun frame() {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun show() = compose.setContent {
        RaccoonTailTheme {
            MiniPlayerBar(
                state = state,
                visibility = rememberMiniPlayerVisibility(state != null),
                slides = true,
                onOpen = { touched += "abrir" },
                onPlayPause = { touched += "pausa" },
                onStop = { touched += "detener" }
            )
        }
    }
}
