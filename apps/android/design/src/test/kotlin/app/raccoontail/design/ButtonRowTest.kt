package app.raccoontail.design

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.test.assertHeightIsEqualTo
import androidx.compose.ui.test.assertLeftPositionInRootIsEqualTo
import androidx.compose.ui.test.assertTopPositionInRootIsEqualTo
import androidx.compose.ui.test.assertWidthIsEqualTo
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.unit.dp
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class ButtonRowTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `si caben van en la misma linea y miden lo mismo`() {
        show(60, 90)

        compose.onNodeWithTag("0").assertWidthIsEqualTo(100.dp)
        compose
            .onNodeWithTag("1")
            .assertWidthIsEqualTo(100.dp)
            .assertLeftPositionInRootIsEqualTo(108.dp)
            .assertTopPositionInRootIsEqualTo(0.dp)
    }

    @Test
    fun `si uno no cabe en su mitad baja a otra linea`() {
        // Entre los dos sí cabrían, pero no con el mismo ancho.
        show(60, 120)

        compose.onNodeWithTag("0").assertWidthIsEqualTo(208.dp)
        compose
            .onNodeWithTag("1")
            .assertWidthIsEqualTo(208.dp)
            .assertTopPositionInRootIsEqualTo(56.dp)
    }

    @Test
    fun `con tres el que sobra ocupa su linea entera`() {
        show(90, 90, 90)

        compose
            .onNodeWithTag("2")
            .assertWidthIsEqualTo(208.dp)
            .assertHeightIsEqualTo(48.dp)
            .assertTopPositionInRootIsEqualTo(56.dp)
    }

    private fun show(vararg widths: Int) = compose.setContent {
        Box(Modifier.width(208.dp)) {
            ButtonRow {
                widths.forEachIndexed { index, width ->
                    Box(Modifier.testTag("$index").width(width.dp).height(48.dp))
                }
            }
        }
    }
}
