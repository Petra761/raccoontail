package app.raccoontail.series

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class RemoveSeriesDialogTest {
    @get:Rule
    val compose = createComposeRule()

    private val touched = mutableListOf<String>()

    @Test
    fun `dice cuantos tomos pierden su progreso`() {
        show(1.0, 2.0, 3.0)

        compose.onNodeWithText("¿Quitar Overlord de la biblioteca?").assertIsDisplayed()
        compose
            .onNodeWithText(
                "Se borrarán el progreso, los marcadores y los estados de sus 3 tomos. " +
                    "Esto no se puede deshacer."
            ).assertIsDisplayed()
        compose
            .onNodeWithText(
                "Los archivos siguen en tu carpeta y pasan a Ajustes, en Archivos ignorados."
            ).assertIsDisplayed()

        compose.onNodeWithText("Cancelar").performClick()
        compose.onNodeWithText("Quitar").performClick()
        assertEquals(listOf("cancelar", "quitar"), touched)
    }

    @Test
    fun `con un solo tomo no habla de varios`() {
        show(null)

        compose
            .onNodeWithText(
                "Se borrarán su progreso, sus marcadores y su estado. " +
                    "Esto no se puede deshacer."
            ).assertIsDisplayed()
        compose
            .onNodeWithText(
                "El archivo sigue en tu carpeta y pasa a Ajustes, en Archivos ignorados."
            ).assertIsDisplayed()
    }

    @Test
    fun `si ningun archivo esta en la carpeta no lo promete`() {
        show(1.0, isMissing = true)

        compose.onNodeWithText("sigue en tu carpeta", substring = true).assertDoesNotExist()
    }

    private fun show(vararg numbers: Double?, isMissing: Boolean = false) {
        val volumes =
            numbers.mapIndexed { index, number ->
                val id = index.toLong()
                val file = ShelfFile(id, "$id", "$id.epub", "es", isMissing, null, null, 0)
                ShelfVolume(id, number, listOf(file))
            }
        val series = ShelfSeries(1, "Overlord", emptyList(), volumes, SeriesKind.LIGHT_NOVEL)
        compose.setContent {
            RaccoonTailTheme {
                RemoveSeriesDialog(
                    series = series,
                    onRemove = { touched += "quitar" },
                    onDismiss = { touched += "cancelar" }
                )
            }
        }
    }
}
