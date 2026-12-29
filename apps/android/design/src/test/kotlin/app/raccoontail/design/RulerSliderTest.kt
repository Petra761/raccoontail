package app.raccoontail.design

import androidx.compose.foundation.layout.width
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeRight
import androidx.compose.ui.text.TextLayoutResult
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class RulerSliderTest {
    @get:Rule
    val compose = createComposeRule()

    private var value: Float? by mutableStateOf(100f)
    private val drags = mutableListOf<Boolean>()

    @Test
    fun `arrastrar hasta el final elige el ultimo valor`() {
        show()

        compose.onNodeWithContentDescription("Tamaño").performTouchInput { swipeRight() }

        assertEquals(120f, value)
    }

    @Test
    fun `avisa de cuando se empieza a arrastrar y de cuando se suelta`() {
        show()

        compose.onNodeWithContentDescription("Tamaño").performTouchInput { swipeRight() }

        assertEquals(listOf(true, false), drags)
    }

    @Test
    fun `un toque elige la marca sin contar como arrastre`() {
        show()

        compose.onNodeWithContentDescription("Tamaño").performTouchInput { click(centerRight) }

        assertEquals(120f, value)
        assertEquals(emptyList<Boolean>(), drags)
    }

    @Test
    fun `con la accion de TalkBack sube un paso, aunque se quede entre dos`() {
        show()
        val ruler = compose.onNodeWithContentDescription("Tamaño")
        ruler.assertRangeInfoEquals(ProgressBarRangeInfo(1f, 0f..3f, steps = 2))

        // TalkBack puede pedir menos de un paso entero.
        ruler.performSemanticsAction(SemanticsActions.SetProgress) { assertTrue(it(1.15f)) }

        assertEquals(110f, value)
    }

    @Test
    fun `los botones mueven un paso y se detienen en los extremos`() {
        show()

        compose.onNodeWithContentDescription("Reducir tamaño").performClick().performClick()
        assertEquals(90f, value)

        compose.onNodeWithContentDescription("Aumentar tamaño").performClick()
        assertEquals(100f, value)
    }

    @Test
    fun `sin valor elegido empieza por el que se le da`() {
        value = null
        show(whenUnset = 110f)

        compose.onNodeWithContentDescription("Aumentar tamaño").performClick()

        assertEquals(110f, value)
    }

    @Test
    @GraphicsMode(GraphicsMode.Mode.NATIVE)
    fun `con la letra al 200 % el nombre no se parte por la mitad`() {
        compose.setContent {
            RaccoonTailTheme {
                CompositionLocalProvider(
                    LocalDensity provides Density(LocalDensity.current.density, fontScale = 2f)
                ) {
                    RulerSlider(
                        label = "Interlineado",
                        valueText = "Original",
                        steps = listOf(1.2f, 1.3f, 1.4f),
                        value = null,
                        onChange = {},
                        less = {},
                        more = {},
                        modifier = Modifier.width(361.dp)
                    )
                }
            }
        }

        val layouts = mutableListOf<TextLayoutResult>()
        compose
            .onNodeWithText("Interlineado", useUnmergedTree = true)
            .performSemanticsAction(SemanticsActions.GetTextLayoutResult) { it(layouts) }

        assertEquals(1, layouts.single().lineCount)
    }

    private fun show(whenUnset: Float = 100f) = compose.setContent {
        RaccoonTailTheme {
            RulerSlider(
                label = "Tamaño",
                valueText = "$value",
                steps = listOf(90f, 100f, 110f, 120f),
                value = value,
                onChange = { value = it },
                onDragChange = { drags += it },
                whenUnset = whenUnset,
                less = {},
                more = {}
            )
        }
    }
}
