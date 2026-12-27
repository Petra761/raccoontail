package app.raccoontail.reader

import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.semantics.SemanticsActions
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertRangeInfoEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performSemanticsAction
import androidx.compose.ui.test.performTouchInput
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class SectionBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val sections =
        listOf(
            BookSection("Prólogo", 0, 0f, 0.1f),
            BookSection("Capítulo 1", 0, 0.1f, 0.6f),
            BookSection("Capítulo 2", 0, 0.6f, 1f)
        )
    private val jumps = mutableListOf<Float>()

    @Test
    fun `al arrastrar dice a donde iria y salta solo al soltar`() {
        show()
        val bar = compose.onNodeWithContentDescription("Avance del libro")

        bar.performTouchInput {
            down(Offset(width * 0.3f, centerY))
            moveTo(Offset(width * 0.5f, centerY))
            moveTo(Offset(width * 0.75f, centerY))
        }
        // En el globo y en la propia barra.
        compose.onAllNodesWithText("Capítulo 2").assertCountEquals(2)
        assertEquals(emptyList<Float>(), jumps)

        bar.performTouchInput { up() }
        assertEquals(1, jumps.size)
        // El margen de los lados no cuenta.
        assertEquals(0.78f, jumps.single(), 0.02f)
    }

    @Test
    fun `los margenes llevan al principio y al final`() {
        show()
        val bar = compose.onNodeWithContentDescription("Avance del libro")

        bar.performTouchInput {
            down(Offset(2f, centerY))
            up()
        }
        bar.performTouchInput {
            down(Offset(width - 2f, centerY))
            up()
        }

        assertEquals(listOf(0f, 1f), jumps)
    }

    @Test
    fun `con TalkBack es un control de cien pasos`() {
        show()
        val bar = compose.onNodeWithContentDescription("Avance del libro")

        // Android reparte el rango entre los pasos: cada uno es un 1 %.
        bar.assertRangeInfoEquals(ProgressBarRangeInfo(0.3f, 0f..1f, steps = 99))
        bar.performSemanticsAction(SemanticsActions.SetProgress) { it(0.31f) }

        assertEquals(listOf(0.31f), jumps)
    }

    @Test
    fun `el separador vuelve y tambien se puede quitar`() {
        val done = mutableListOf<String>()
        compose.setContent {
            RaccoonTailTheme {
                ReturnMark(
                    text = "Volver a Capítulo 3",
                    onReturn = { done += "volver" },
                    onDismiss = { done += "quitar" }
                )
            }
        }

        compose.onNodeWithText("Volver a Capítulo 3").performClick()
        compose.onNodeWithContentDescription("Quedarse aquí").performClick()

        assertEquals(listOf("volver", "quitar"), done)
    }

    private fun show() = compose.setContent {
        RaccoonTailTheme {
            ReaderBottomBar(
                chapter = "Capítulo 1",
                progress = 0.3f,
                sections = sections,
                onSeek = { jumps += it },
                onTocClick = {},
                onAppearanceClick = {},
                onListenClick = {}
            )
        }
    }
}
