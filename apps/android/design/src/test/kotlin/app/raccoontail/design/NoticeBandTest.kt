package app.raccoontail.design

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.ui.Modifier
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

@RunWith(RobolectricTestRunner::class)
class NoticeBandTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `tocar el aviso no toca lo que hay detras`() {
        val touched = mutableListOf<String>()
        compose.setContent {
            RaccoonTailTheme {
                Box(Modifier.fillMaxSize().clickable { touched += "detrás" })
                NoticeBand("Marcador borrado", "Deshacer", onAction = { touched += "deshacer" })
            }
        }

        compose.onNodeWithText("Marcador borrado").performTouchInput { click() }
        compose.onNodeWithText("Deshacer").performClick()

        assertEquals(listOf("deshacer"), touched)
    }
}
