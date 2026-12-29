package app.raccoontail.series

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.remember
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.previewShelf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h2000dp")
@RunWith(RobolectricTestRunner::class)
class SeriesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val reading = previewShelf().first()

    @Test
    fun `el tomo que se lee dice por donde va`() {
        show(reading)

        // Todo en el mismo sitio: TalkBack lo lee de una vez.
        row("Tomo 2").assert(hasText("60", substring = true)).assert(hasText("Leyendo"))
        row("Tomo 1").assert(hasText("Terminado"))
    }

    @Test
    @Config(fontScale = 2f)
    fun `con la letra grande tambien lo dice`() {
        show(reading)

        row("Tomo 2").assert(hasText("60", substring = true)).assert(hasText("Leyendo"))
    }

    @Test
    fun `el archivo que falta se dice en su tomo`() {
        show(previewShelf()[1])

        row("Tomo 6").assert(hasText("Archivo no encontrado"))
        row("Tomo 5").assert(!hasText("Archivo no encontrado"))
    }

    @Test
    fun `el boton sigue con el tomo por el que se va`() {
        show(reading)

        compose.onNodeWithText("Seguir con el tomo 2").performClick()
        compose.onNodeWithContentDescription("Opciones de Tomo 3").performClick()
        compose.onNodeWithContentDescription("Quitar de favoritos").performClick()

        assertEquals(listOf("abrir 2.0", "menú 3.0", "favorito false"), events)
    }

    private fun row(name: String) = compose.onNode(hasText(name) and hasLongClick)

    private val hasLongClick =
        SemanticsMatcher.keyIsDefined(androidx.compose.ui.semantics.SemanticsActions.OnLongClick)

    private fun show(series: ShelfSeries) = compose.setContent {
        RaccoonTailTheme {
            SeriesContent(
                uiState = SeriesUiState(series, showSpines = true),
                onBack = {},
                actions =
                    ShelfActions(
                        onOpen = { _, volume -> events += "abrir ${volume.number}" },
                        onMenu = { _, volume -> events += "menú ${volume.number}" },
                        onSeries = {}
                    ),
                onFavorite = { events += "favorito $it" },
                onIdentify = {},
                onFinishSeries = {},
                onRemove = {},
                snackbar = remember { SnackbarHostState() }
            )
        }
    }
}
