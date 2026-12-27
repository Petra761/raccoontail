package app.raccoontail.design

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.performClick
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class RibbonTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `se anuncia como activada cuando la pagina esta marcada`() {
        var marked by mutableStateOf(false)
        compose.setContent {
            RaccoonTailTheme { Ribbon(marked = marked, onToggle = { marked = !marked }) }
        }

        val ribbon = compose.onNodeWithContentDescription("Marcador de esta página")
        ribbon.assertIsOff().performClick()

        ribbon.assertIsOn()
    }
}
