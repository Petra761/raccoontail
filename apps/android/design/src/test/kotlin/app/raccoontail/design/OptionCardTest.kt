package app.raccoontail.design

import androidx.compose.foundation.layout.Row
import androidx.compose.material3.Text
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class OptionCardTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `la elegida se anuncia como elegida y tocar otra avisa`() {
        val chosen = mutableListOf<String>()
        compose.setContent {
            RaccoonTailTheme {
                Row {
                    for (label in listOf("Serif", "Sans")) {
                        OptionCard(
                            label = label,
                            selected = label == "Serif",
                            onClick = { chosen += label },
                            modifier = Modifier.weight(1f)
                        ) {
                            Text("Aa")
                        }
                    }
                }
            }
        }

        compose.onNodeWithText("Serif").assertIsSelected()
        compose.onNodeWithText("Sans").assertIsNotSelected().performClick()

        assertEquals(listOf("Sans"), chosen)
    }
}
