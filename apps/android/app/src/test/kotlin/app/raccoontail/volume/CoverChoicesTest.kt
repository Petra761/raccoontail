package app.raccoontail.volume

import androidx.compose.foundation.layout.Column
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.series.CoverOptions
import app.raccoontail.data.series.FileCover
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.shelf.previewShelf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class CoverChoicesTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val spanish = FileCover("/es.jpg", "es.epub", "es")
    private val english = FileCover("/en.jpg", "en.epub", "en")
    private val work = SavedWork(1, MAKEINE, coverPath = "/obra.jpg")

    @Test
    fun `marca la actual y pone la que se toca`() {
        show(CoverOptions(1, current = "/es.jpg", listOf(spanish), work, user = null))

        compose.onNodeWithText("Del archivo").assertIsSelected()
        compose.onNodeWithText("Del catálogo").assertIsNotSelected().performClick()
        compose.onNodeWithText("Elegir imagen").performClick()

        assertEquals(listOf("/obra.jpg CATALOG", "elegir"), events)
        compose
            .onNodeWithText("La del catálogo es de toda la serie, no de este tomo.")
            .assertIsDisplayed()
    }

    @Test
    fun `con varios archivos dice el idioma de cada uno`() {
        show(CoverOptions(1, current = null, listOf(spanish, english), null, user = null))

        compose.onNodeWithText("Archivo en español").performClick()
        compose.onNodeWithText("Archivo en inglés").assertIsDisplayed()

        assertEquals(listOf("/es.jpg FILE"), events)
        compose.onNodeWithText("Del catálogo").assertDoesNotExist()
    }

    @Test
    fun `si el idioma se repite los distingue el nombre del archivo`() {
        val other = spanish.copy(path = "/es2.jpg", fileName = "otra.epub")
        show(CoverOptions(1, current = null, listOf(spanish, other), null, user = null))

        compose.onNodeWithText("es.epub").assertIsDisplayed()
        compose.onNodeWithText("otra.epub").assertIsDisplayed()
    }

    @Test
    fun `la imagen del usuario sigue ahi aunque lleve otra`() {
        show(CoverOptions(1, current = "/es.jpg", listOf(spanish), null, user = "/mia.jpg"))

        compose.onNodeWithText("Elegir otra").assertIsDisplayed()
        compose.onNodeWithText("Tu imagen").assertIsNotSelected().performClick()

        assertEquals(listOf("/mia.jpg USER"), events)
    }

    @Test
    fun `si la actual no es ninguna de las demas tambien se ve`() {
        show(CoverOptions(1, current = "/vieja.jpg", listOf(spanish), null, user = null))

        compose.onNodeWithText("La actual").assertIsSelected()
    }

    @Test
    fun `si la del catalogo no se pudo traer lo explica`() {
        show(
            CoverOptions(1, null, listOf(spanish), work.copy(coverPath = null), user = null),
            catalogFailed = true
        )

        compose
            .onNodeWithText("No se pudo traer la del catálogo. Prueba con conexión.")
            .assertIsDisplayed()
        compose.onNodeWithText("Del catálogo").assertDoesNotExist()
    }

    private fun show(options: CoverOptions, catalogFailed: Boolean = false) {
        val series = previewShelf().first()
        compose.setContent {
            RaccoonTailTheme {
                Column {
                    CoverChoices(
                        dialog =
                            VolumeDialog.Cover(
                                series,
                                series.volumes.first(),
                                options,
                                catalogFailed
                            ),
                        onChoose = { path, source: CoverSource -> events += "$path $source" },
                        onPickImage = { events += "elegir" }
                    )
                }
            }
        }
    }
}
