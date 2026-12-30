package app.raccoontail.main

import androidx.compose.material3.Surface
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toPixelMap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class FirstScanSceneTest {
    @get:Rule
    val compose = createComposeRule()

    private var content by mutableStateOf<MainContent>(MainContent.NoFolders)
    private var chosen = 0
    private var backups = 0

    @Test
    fun `la repisa se llena al paso de la revision`() {
        assertEquals(0, filledSpots(done = 0, total = 0, spots = 14))
        assertEquals(0, filledSpots(done = 1, total = 124, spots = 14))
        assertEquals(7, filledSpots(done = 62, total = 124, spots = 14))
        assertEquals(14, filledSpots(done = 124, total = 124, spots = 14))
        assertEquals(14, filledSpots(done = 3, total = 3, spots = 14))
    }

    @Test
    fun `sin carpetas se elige una`() {
        show()
        compose.onNodeWithText("Elige dónde guardas tus libros").assertExists()

        compose.onNodeWithText("Elegir carpeta").performClick()

        assertEquals(1, chosen)
    }

    @Test
    fun `quien estrena celular puede empezar por su respaldo`() {
        show()

        compose.onNodeWithText("Ya tengo un respaldo").performClick()
        assertEquals(1, backups)

        // Ya hay carpeta: lo que falta es otra cosa.
        content = MainContent.NoBooks("Novelas")
        compose.onNodeWithText("Ya tengo un respaldo").assertDoesNotExist()
    }

    @Test
    fun `mientras no se sabe cuantos hay no dice ningun numero`() {
        content = MainContent.FirstScan("Novelas", done = 0, total = 0)
        show()

        compose.onNodeWithText("Revisando «Novelas»").assertExists()
        compose.onAllNodesWithText("libros", substring = true).fetchSemanticsNodes().let {
            assertEquals(0, it.size)
        }
        assertEquals(null, announced())
    }

    @Test
    fun `el contador cambia con cada libro pero no se anuncia cada vez`() {
        content = MainContent.FirstScan("Novelas", done = 40, total = 124)
        show()
        compose.onNodeWithText("40 de 124 libros").assertExists()
        assertEquals("40 de 124 libros", announced())

        content = MainContent.FirstScan("Novelas", done = 41, total = 124)
        compose.onNodeWithText("41 de 124 libros").assertExists()
        assertEquals("40 de 124 libros", announced())

        content = MainContent.FirstScan("Novelas", done = 62, total = 124)
        compose.waitForIdle()
        assertEquals("62 de 124 libros", announced())
    }

    @Test
    fun `al terminar no se olvida de la cuenta aunque llegue un estado sin cifras`() {
        content = MainContent.FirstScan("Novelas", done = 20, total = 20)
        show()

        content = MainContent.FirstScan("Novelas", done = 0, total = 0)
        compose.onNodeWithText("20 de 20 libros").assertExists()

        // Otra carpeta empieza de cero.
        content = MainContent.FirstScan("Otra", done = 0, total = 0)
        compose.onNodeWithText("20 de 20 libros").assertDoesNotExist()
    }

    @Test
    fun `al empezar la revision los textos acaban viendose`() {
        show()

        content = MainContent.FirstScan("Novelas", done = 0, total = 0)
        compose.waitForIdle()

        // Los textos entran poco a poco: al final tienen que verse del todo.
        val title = compose.onNodeWithText("Revisando «Novelas»").captureToImage().toPixelMap()
        val background = title[0, 0]
        val isWritten =
            (0 until title.width).any { x ->
                (0 until title.height).any { y -> title[x, y].luminance() < 0.1f }
            }
        assertTrue(background.luminance() > 0.5f && isWritten)
    }

    @Test
    fun `sin EPUB nombra la carpeta y deja elegir otra`() {
        content = MainContent.NoBooks("Documentos")
        show()
        compose.onNodeWithText("No encontramos EPUB en «Documentos»").assertExists()

        compose.onNodeWithText("Elegir otra carpeta").performClick()

        assertEquals(1, chosen)
    }

    /** Lo que TalkBack dice solo, sin que se toque. */
    private fun announced(): String? = compose
        .onAllNodes(SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion))
        .fetchSemanticsNodes()
        .singleOrNull()
        ?.config
        ?.get(SemanticsProperties.ContentDescription)
        ?.single()

    private fun show() = compose.setContent {
        RaccoonTailTheme {
            Surface {
                FirstScanScene(content, onChooseFolder = { chosen++ }, onUseBackup = { backups++ })
            }
        }
    }
}
