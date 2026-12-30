package app.raccoontail.ignored

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.design.theme.RaccoonTailTheme
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class IgnoredFilesScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var files by mutableStateOf(emptyList<IgnoredFile>())
    private val restored = mutableListOf<Long>()

    @Test
    fun `cada ignorado dice su motivo`() {
        show(*IgnoreReason.entries.toTypedArray())

        listOf(
            "Copia exacta",
            "Reemplazado por otro archivo",
            "Quitado de la biblioteca",
            "No se puede abrir"
        ).forEach { compose.onNodeWithText(it).assertExists() }
    }

    @Test
    fun `al recuperar el ultimo queda la pantalla vacia con su texto`() {
        show(IgnoreReason.DUPLICATE)

        compose.onNodeWithContentDescription("Recuperar libro_1.epub").performClick()

        compose.onNodeWithText("Nada ignorado").assertExists()
        assertEquals(listOf(1L), restored)
    }

    @Test
    fun `el que se esta yendo no se recupera dos veces`() {
        show(IgnoreReason.DUPLICATE, IgnoreReason.REPLACED)
        compose.mainClock.autoAdvance = false

        compose.onNodeWithContentDescription("Recuperar libro_1.epub").performClick()
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
        compose.mainClock.advanceTimeBy(100)

        compose.onNodeWithContentDescription("Recuperar libro_1.epub").assertIsNotEnabled()
        assertEquals(listOf(1L), restored)
    }

    private fun show(vararg reasons: IgnoreReason) {
        files =
            reasons.mapIndexed { index, reason ->
                IgnoredFile(index + 1L, "libro_${index + 1}.epub", reason)
            }
        compose.setContent {
            RaccoonTailTheme {
                IgnoredFilesContent(
                    files = files,
                    onBack = {},
                    onRestore = {
                        restored += it.fileId
                        files = files - it
                    }
                )
            }
        }
    }
}
