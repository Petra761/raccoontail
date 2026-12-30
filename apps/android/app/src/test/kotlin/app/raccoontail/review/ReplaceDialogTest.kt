package app.raccoontail.review

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class ReplaceDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private val touched = mutableListOf<String>()

    @Test
    fun `dice los dos archivos y que pasa con los marcadores`() = show()

    /** Los botones se quedan a la vista aunque el texto no quepa. */
    @Test
    @Config(fontScale = 2f)
    fun `con la letra grande tambien`() = show()

    private fun show() {
        val current = ShelfFile(9, "9", "faro_04.epub", "es", false, 0.12, null, 3)
        val entry =
            ReviewEntry.SameVolume(
                book =
                    PendingBook(
                        fileId = 1,
                        uri = "1",
                        fileName = "faro_04_v2.epub",
                        title = "El faro",
                        volumeNumber = 4.0,
                        kind = SeriesKind.LIGHT_NOVEL
                    ),
                seriesTitle = "El faro",
                volume = ShelfVolume(1, 4.0, listOf(current)),
                current = current
            )
        compose.setContent {
            RaccoonTailTheme {
                ReplaceDialog(entry, { touched += "reemplazar" }, { touched += "cancelar" })
            }
        }

        compose.onNodeWithText("Cancelar").assertIsDisplayed().performClick()
        compose.onNodeWithText("Reemplazar").assertIsDisplayed().performClick()
        assertEquals(listOf("cancelar", "reemplazar"), touched)

        for (text in listOf(
            "¿Reemplazar el archivo del tomo 4?",
            "nuevo: faro_04_v2.epub",
            "actual: faro_04.epub",
            "Tus 3 marcadores se quedan con el archivo actual."
        )) {
            compose.onNodeWithText(text).performScrollTo().assertIsDisplayed()
        }
    }
}
