package app.raccoontail.edit

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.runtime.MutableState
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assert
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.StateRestorationTester
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTextReplacement
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.SeriesKind
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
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
class EditBooksScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val saved = mutableListOf<BookForm>()

    @Test
    fun `el titulo que se escribe aparece en la tapa`() {
        show(book(1))
        val before = cover()

        compose.onNodeWithContentDescription(TITLE).performTextReplacement("El faro")

        assertFalse(before.sameAs(cover()))

        compose.onNodeWithContentDescription(TITLE).performTextReplacement("x91k")
        assertTrue(before.sameAs(cover()))
    }

    @Test
    fun `sin titulo lo pide y no deja guardar`() {
        show(book(1))
        compose.onNodeWithText("Guardar").assertIsEnabled()

        compose.onNodeWithContentDescription(TITLE).performTextReplacement("")

        compose.onNodeWithText("Guardar").assertIsNotEnabled()
        // TalkBack lo lee con el campo.
        compose
            .onNodeWithContentDescription(TITLE)
            .assert(SemanticsMatcher.expectValue(SemanticsProperties.Error, "Escribe un título"))
    }

    @Test
    fun `se guardan el titulo en una linea y el tipo elegido`() {
        show(book(1))

        compose.onNodeWithContentDescription(TITLE).performTextReplacement("El faro\nde las seis")
        compose.onNodeWithText("Otros").performClick()
        compose.onNodeWithText("Guardar").performClick()

        assertEquals("El faro de las seis", saved.single().title)
        assertEquals(SeriesKind.OTHER, saved.single().kind)
    }

    @Test
    fun `con varios archivos cada uno conserva su tomo`() {
        show(book(1), book(2))

        compose.onNodeWithText("2 archivos", substring = true).assertIsDisplayed()
        compose.onNodeWithContentDescription("Tomo").assertDoesNotExist()
    }

    @Test
    fun `lo escrito se conserva aunque Android cierre la app`() {
        val restoration = StateRestorationTester(compose)
        // Al volver, los libros tardan un poco en leerse otra vez.
        lateinit var books: MutableState<List<PendingBook>>
        var isBack = false
        restoration.setContent {
            books = remember { mutableStateOf(if (isBack) emptyList() else listOf(book(1))) }
            Content(books.value)
        }
        compose.onNodeWithContentDescription(TITLE).performTextReplacement("El faro")

        isBack = true
        restoration.emulateSavedInstanceStateRestore()
        compose.onNodeWithContentDescription(TITLE).assertDoesNotExist()
        books.value = listOf(book(1))

        compose.onNodeWithText("Guardar").performClick()
        assertEquals("El faro", saved.single().title)
    }

    /** La repisa, sin la barra de encima ni los campos de debajo. */
    private fun cover(): Bitmap {
        val screen = compose.onRoot().captureToImage().asAndroidBitmap()
        return Bitmap.createBitmap(screen, 0, 70, screen.width, 160)
    }

    private fun book(id: Long) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "x91k_$id.epub",
        title = "x91k",
        volumeNumber = null,
        kind = SeriesKind.LIGHT_NOVEL
    )

    private fun show(vararg books: PendingBook) = compose.setContent { Content(books.toList()) }

    @Composable
    private fun Content(books: List<PendingBook>) = RaccoonTailTheme {
        EditBooksContent(
            books = books,
            colors = null,
            onClose = {},
            onSearchInCatalog = {},
            onSave = { saved += it }
        )
    }

    private companion object {
        const val TITLE = "Título de la serie o del libro"
    }
}
