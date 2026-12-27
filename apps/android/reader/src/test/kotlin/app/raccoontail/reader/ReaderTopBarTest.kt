package app.raccoontail.reader

import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.series.BookInLibrary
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
class ReaderTopBarTest {
    @get:Rule
    val compose = createComposeRule()

    private val touched = mutableListOf<String>()

    @Test
    fun `los tres puntos cambian de archivo e identifican el libro`() {
        show(book(file(1), file(2)))

        openMenu()
        compose.onNodeWithText("Cambiar archivo").performClick()
        openMenu()
        compose.onNodeWithText("Identificar libro").performClick()

        assertEquals(listOf("archivo", "identificar"), touched)
        compose.onNodeWithText("Identificar libro").assertDoesNotExist()
    }

    @Test
    fun `con un solo archivo a mano no hay otro que elegir`() {
        show(book(file(1), file(2, isMissing = true)))

        openMenu()

        compose.onNodeWithText("Identificar libro").assertExists()
        compose.onNodeWithText("Cambiar archivo").assertDoesNotExist()
    }

    @Test
    fun `un libro fuera de la biblioteca no tiene tres puntos`() {
        show(null)

        compose.onNodeWithContentDescription("Más opciones").assertDoesNotExist()
    }

    private fun openMenu() {
        compose.onNodeWithContentDescription("Más opciones").performClick()
    }

    private fun show(inLibrary: BookInLibrary?) = compose.setContent {
        RaccoonTailTheme {
            ReaderTopBar(
                title = "Libro",
                chapter = null,
                inLibrary = inLibrary,
                isPageMarked = false,
                onBack = {},
                onRibbonClick = {},
                onChooseFile = { touched += "archivo" },
                onIdentify = { touched += "identificar" }
            )
        }
    }

    private fun book(vararg files: ShelfFile): BookInLibrary {
        val volume = ShelfVolume(1, 2.0, files.toList())
        val series =
            ShelfSeries(1, "Serie", emptyList(), listOf(volume), SeriesKind.LIGHT_NOVEL)
        return BookInLibrary(series, volume)
    }

    private fun file(id: Long, isMissing: Boolean = false) =
        ShelfFile(id, "content://$id", "$id.epub", "es", isMissing, null, null, 0)
}
