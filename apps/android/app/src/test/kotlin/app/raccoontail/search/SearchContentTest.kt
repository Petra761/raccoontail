package app.raccoontail.search

import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasSetTextAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.longClick
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextInput
import androidx.compose.ui.test.performTouchInput
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.LibrarySearch
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.previewShelf
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class SearchContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val events = mutableListOf<String>()
    private val field = TextFieldState()
    private val pending =
        PendingBook(1, "content://1", "a.epub", "Serie nueva", 1.0, SeriesKind.LIGHT_NOVEL)
    private val library =
        LibrarySearch(
            previewShelf().map { it.copy(otherTitles = listOf("Otro nombre ${it.id}")) },
            listOf(pending)
        )

    @Test
    fun `con el campo vacio salen las recientes y se borran de una en una`() {
        show(text = "", recent = listOf("makeine", "otaku"))

        compose.onNodeWithContentDescription("Borrar «otaku» de las búsquedas").performClick()
        compose.onNodeWithText("makeine").performClick()
        // Se puede seguir escribiendo por el final.
        compose.onNode(hasSetTextAction()).performTextInput(" 3")

        assertEquals(listOf("olvidar otaku"), events)
        assertEquals("makeine 3", field.text.toString())
    }

    @Test
    fun `una serie dice con que titulo coincide y abre su ficha`() {
        show(text = "nombre 1")

        compose.onNodeWithText("Coincide con: Otro nombre 1").assertIsDisplayed()
        compose.onNodeWithText("Tomo 2 de 8").performClick()

        assertEquals(listOf("recordar nombre 1", "serie 1"), events)
    }

    @Test
    fun `un tomo se abre al tocarlo y mantenerlo pulsado muestra su menu`() {
        show(text = "ejemplo a 3")
        val volume = compose.onNodeWithText("Tomo 3 · Pendiente")

        volume.performClick()
        volume.performTouchInput { longClick() }

        assertEquals(listOf("recordar ejemplo a 3", "abrir 102", "menú 102"), events)
    }

    @Test
    fun `avisa de los libros en revision`() {
        show(text = "nueva")

        compose.onNodeWithText("1 libro en revisión coincide").performClick()

        assertEquals(listOf("recordar nueva", "revisión"), events)
    }

    @Test
    fun `sin resultados lo dice y da una pista`() {
        show(text = "xyz")

        compose.onNodeWithText("No hay nada con «xyz» en tu biblioteca").assertIsDisplayed()
    }

    @Test
    fun `la equis borra lo escrito y buscar en el teclado lo recuerda`() {
        show(text = "over")

        compose.onNode(hasSetTextAction()).performImeAction()
        assertEquals(listOf("recordar over"), events)

        compose.onNodeWithContentDescription("Borrar lo escrito").performClick()
        assertEquals("", field.text.toString())
    }

    private fun show(text: String, recent: List<String> = emptyList()) {
        field.setTextAndPlaceCursorAtEnd(text)
        compose.setContent {
            RaccoonTailTheme {
                SearchContent(
                    state = SearchUiState(text, library.find(text), recent),
                    field = field,
                    events =
                        SearchEvents(
                            onRemember = { events += "recordar $text" },
                            onForget = { events += "olvidar $it" },
                            onReview = { events += "revisión" },
                            onBack = {}
                        ),
                    actions =
                        ShelfActions(
                            onOpen = { _, volume -> events += "abrir ${volume.id}" },
                            onMenu = { _, volume -> events += "menú ${volume.id}" },
                            onSeries = { events += "serie $it" }
                        ),
                    snackbar = SnackbarHostState()
                )
            }
        }
    }
}
