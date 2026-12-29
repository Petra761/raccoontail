package app.raccoontail.ending

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class EndOfVolumeTest {
    @get:Rule
    val compose = createComposeRule()

    /** Lo que se fue tocando. */
    private val touched = mutableListOf<String>()

    @Test
    fun `terminado y con el que sigue`() {
        show(endOf(2.0, 1.0, 2.0, 3.0))

        title("Terminaste\nel tomo 2").assertIsDisplayed()
        compose.onNodeWithText("Sigue: tomo 3").assertIsDisplayed()
        compose.onNodeWithText("Marcar como terminado").assertDoesNotExist()
        tap("Empezar tomo 3")
        tap("Volver a la biblioteca")
        compose.onNodeWithContentDescription("Volver").performClick()

        assertEquals(listOf("empezar 3.0", "biblioteca", "volver"), touched)
    }

    @Test
    fun `terminado y sin el que sigue`() {
        show(endOf(2.0, 1.0, 2.0))

        title("Terminaste\nel tomo 2").assertIsDisplayed()
        compose.onNodeWithText("Aún no tienes\nel tomo 3").assertIsDisplayed()
        tap("Volver a la biblioteca")

        assertEquals(listOf("biblioteca"), touched)
    }

    @Test
    fun `solo ojeado se puede marcar como terminado`() {
        show(endOf(2.0, 1.0, 2.0, 3.0, status = ReadingStatus.PENDING))

        title("Fin\ndel tomo 2").assertIsDisplayed()
        compose.onNodeWithText("Empezar tomo 3").assertExists()
        tap("Marcar como terminado")

        assertEquals(listOf("terminar"), touched)
    }

    @Test
    fun `un libro sin numero dice su titulo y no espera otro`() {
        show(endOf(null, null))

        title("Terminaste\nLa estación de Minami").assertIsDisplayed()
        compose.onNodeWithText("Aún no", substring = true).assertDoesNotExist()
        compose.onNodeWithText("Volver a la biblioteca").assertExists()
    }

    @Test
    fun `lo que falta es siempre un tomo entero`() {
        assertEquals(3.0, endOf(2.0, 2.0).missingNumber)
        assertEquals(2.0, endOf(1.5, 1.0, 1.5).missingNumber)
        assertNull(endOf(null, null).missingNumber)
        assertNull(endOf(1.5, 1.5, 2.0).missingNumber)
    }

    @Test
    fun `si falta uno en medio lo dice y no ofrece el de despues`() {
        val end = endOf(2.0, 1.0, 2.0, 4.0)
        assertEquals(3.0, end.missingNumber)

        show(end)

        compose.onNodeWithText("Aún no tienes\nel tomo 3").assertIsDisplayed()
        compose.onNodeWithText("Empezar", substring = true).assertDoesNotExist()
    }

    @Test
    fun `los de en medio, como el 2 y medio, tambien siguen`() {
        assertEquals(2.5, endOf(2.0, 2.0, 2.5, 3.0).next?.number)
        assertEquals(3.0, endOf(2.5, 2.5, 3.0).next?.number)
        assertNull(endOf(2.5, 2.5, 4.0).next)
    }

    @Test
    fun `al lado del terminado esta el anterior`() {
        assertEquals(1.5, endOf(2.0, 1.0, 1.5, 2.0, 3.0).previous?.number)
        assertNull(endOf(1.0, 1.0, 2.0).previous)
    }

    private fun title(text: String) = compose.onNodeWithText(text)

    private fun tap(text: String) {
        compose.onNodeWithText(text).performScrollTo().performClick()
    }

    private fun show(state: EndOfVolumeState) = compose.setContent {
        RaccoonTailTheme {
            EndOfVolumeContent(
                state = state,
                onBack = { touched += "volver" },
                onStart = { touched += "empezar ${it.number}" },
                onLibrary = { touched += "biblioteca" },
                onMarkFinished = { touched += "terminar" }
            )
        }
    }

    /** El final del tomo [ended] de una serie que tiene los tomos [numbers]. */
    private fun endOf(
        ended: Double?,
        vararg numbers: Double?,
        status: ReadingStatus = ReadingStatus.FINISHED
    ): EndOfVolumeState {
        val volumes =
            numbers.mapIndexed { index, number ->
                ShelfVolume(index.toLong(), number, files = emptyList(), status = status)
            }
        val series =
            ShelfSeries(1, "La estación de Minami", emptyList(), volumes, SeriesKind.LIGHT_NOVEL)
        return EndOfVolumeState(series, volumes.first { it.number == ended })
    }
}
