package app.raccoontail.volume

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.series.FileLocation
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.shelf.previewShelf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class VolumeDialogsTest {
    @get:Rule
    val compose = createComposeRule()

    private val series = previewShelf()[1]

    @Test
    fun `el estado se elige entre tres opciones`() = chooseStatus()

    @Test
    @Config(fontScale = 2f)
    fun `con la letra grande tambien se elige`() = chooseStatus()

    private fun chooseStatus() {
        val chosen = mutableListOf<ReadingStatus>()
        compose.setContent {
            RaccoonTailTheme { StatusOptions(ReadingStatus.READING, onSelect = { chosen += it }) }
        }

        compose.onNodeWithText("Leyendo").assertIsSelected()
        compose.onNodeWithText("Pendiente").assertIsNotSelected()
        compose.onNodeWithText("Terminado").assertIsNotSelected().performClick()

        assertEquals(listOf(ReadingStatus.FINISHED), chosen)
    }

    @Test
    fun `si falta el archivo dice en que carpeta estaba`() {
        var isClosed = false
        val location = FileLocation("serie_06.epub", "Novelas", "Serie/serie_06.epub")
        compose.setContent {
            RaccoonTailTheme {
                MissingDialog(
                    dialog = VolumeDialog.Missing(series.volumes.last(), location, series),
                    onDismiss = { isClosed = true }
                )
            }
        }

        compose
            .onNodeWithText("«serie_06.epub» estaba en Novelas/Serie.", substring = true)
            .assertExists()
        compose.onNodeWithText("Entendido").performClick()

        assertEquals(true, isClosed)
    }

    @Test
    fun `ver archivo dice el nombre y la carpeta de cada uno`() {
        val locations =
            listOf(
                FileLocation("tomo_es.epub", "Novelas", "Serie/tomo_es.epub"),
                FileLocation("tomo_en.epub", null, "tomo_en.epub")
            )
        compose.setContent {
            RaccoonTailTheme {
                FilesDialog(VolumeDialog.FileInfo(series.volumes.first(), locations), onDismiss = {
                })
            }
        }

        compose.onNodeWithText("tomo_es.epub").assertExists()
        compose.onNodeWithText("En Novelas/Serie").assertExists()
        compose.onNodeWithText("tomo_en.epub").assertExists()
        compose.onNodeWithText("Fuera de tus carpetas").assertExists()
    }
}
