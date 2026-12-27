package app.raccoontail.reader

import android.graphics.Bitmap
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import androidx.compose.ui.test.swipeLeft
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.util.Url
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class IllustrationViewerTest {
    @get:Rule
    val compose = createComposeRule()

    private val illustrations =
        listOf(
            Illustration(Url("a.png")!!, "Yanami en la cafetería", 30, 40),
            Illustration(Url("rota.png")!!, null, 30, 40),
            Illustration(Url("ancha.png")!!, null, 40, 30)
        )

    @Test
    fun `dice cual es y cuantas hay`() {
        show(first = 0)

        compose.onNodeWithContentDescription("Ilustración 1 de 3").assertIsDisplayed()
        compose.onNodeWithContentDescription("Yanami en la cafetería").assertIsDisplayed()
    }

    @Test
    fun `una que no se abre lo dice y deja pasar a la siguiente`() {
        show(first = 1)
        compose
            .onNodeWithText("Esta ilustración no se puede abrir.", substring = true)
            .assertIsDisplayed()

        compose.onRoot().performTouchInput { swipeLeft() }

        compose.onNodeWithContentDescription("Ilustración 3 de 3").assertIsDisplayed()
    }

    @Test
    fun `solo las anchas se pueden enderezar`() {
        show(first = 2)

        compose.onNodeWithContentDescription("Enderezar").performClick()
        compose.onNodeWithContentDescription("Girar").assertIsDisplayed()
    }

    @Test
    fun `las altas no ofrecen girarlas`() {
        show(first = 0)

        compose.onNodeWithContentDescription("Enderezar").assertDoesNotExist()
        compose.onNodeWithContentDescription("Girar").assertDoesNotExist()
    }

    @Test
    @Config(qualifiers = "es-w891dp-h411dp-land")
    fun `con el celular acostado las anchas ya se ven bien`() {
        show(first = 2)

        compose.onNodeWithContentDescription("Enderezar").assertDoesNotExist()
        compose.onNodeWithContentDescription("Girar").assertDoesNotExist()
    }

    @Test
    fun `se cierra con el aspa`() {
        var closed = 0
        show(first = 0, onClose = { closed++ })

        compose.onNodeWithContentDescription("Cerrar").performClick()

        assertEquals(1, closed)
    }

    private fun show(first: Int, onClose: () -> Unit = {}) = compose.setContent {
        RaccoonTailTheme {
            IllustrationViewer(
                illustrations = illustrations,
                first = first,
                load = { illustration ->
                    if (illustration.href.toString() == "rota.png") {
                        null
                    } else {
                        Bitmap.createBitmap(
                            illustration.width,
                            illustration.height,
                            Bitmap.Config.ARGB_8888
                        )
                    }
                },
                loadBackground = { 0x101820 },
                onClose = onClose
            )
        }
    }
}
