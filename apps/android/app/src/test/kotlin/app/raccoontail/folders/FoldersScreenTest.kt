package app.raccoontail.folders

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.design.theme.RaccoonTailTheme
import kotlin.time.Clock
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class FoldersScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var folders by mutableStateOf(listOf(folder(1, "Light novels"), folder(2, "Novelas")))
    private val chosenAgain = mutableListOf<String>()
    private val removed = mutableListOf<String>()

    @Test
    fun `una carpeta sin acceso lo dice y se puede volver a elegir`() {
        folders = listOf(folder(1, "Light novels"), folder(2, "Novelas", hasAccess = false))
        show()

        compose.onNodeWithText("Sin acceso", substring = true).assertExists()
        compose.onNodeWithText("Volver a elegir").performClick()

        assertEquals(listOf("Novelas"), chosenAgain)
    }

    @Test
    fun `quitar una carpeta pide confirmacion y dice que los libros se quedan`() {
        show()
        askToRemove()

        compose.onNodeWithText("Los archivos siguen en la carpeta", substring = true).assertExists()
        assertEquals("todavía no", emptyList<String>(), removed)

        compose.onNodeWithText("Cancelar").performClick()
        assertEquals(emptyList<String>(), removed)

        askToRemove()
        compose.onNodeWithText("Quitar").performClick()
        assertEquals(listOf("Novelas"), removed)
    }

    @Test
    fun `la que se quita termina de irse y las demas se quedan`() {
        show()
        askToRemove()
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText("Quitar").performClick()
        advanceFrames(6)
        assertEquals(listOf("Light novels"), folders.map { it.name })
        compose.onNodeWithText("Novelas").assertExists()

        compose.mainClock.advanceTimeBy(1_000)
        compose.onAllNodesWithText("Novelas").assertCountEquals(0)
        compose.onNodeWithText("Light novels").assertExists()
    }

    @Test
    fun `una recien agregada dice que se esta revisando`() {
        folders = listOf(folder(1, "EPUB").copy(lastScannedAt = null))
        show()

        compose.onNodeWithText("Revisando…").assertExists()
    }

    private fun advanceFrames(count: Int) = repeat(count) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun askToRemove() {
        compose.onNodeWithContentDescription("Opciones de «Novelas»").performClick()
        compose.onNodeWithText("Quitar").performClick()
        // El menú se cierra antes de que salga el aviso, que tiene otro "Quitar".
        compose.waitForIdle()
    }

    private fun folder(id: Long, name: String, hasAccess: Boolean = true) =
        WatchedFolder(id, "content://carpeta/$id", name, hasAccess, 124, Clock.System.now())

    private fun show() = compose.setContent {
        RaccoonTailTheme {
            FoldersContent(
                folders = folders,
                snackbar = SnackbarHostState(),
                onBack = {},
                onAdd = {},
                onChooseAgain = { chosenAgain += it.name },
                onRemove = {
                    removed += it.name
                    folders = folders - it
                }
            )
        }
    }
}
