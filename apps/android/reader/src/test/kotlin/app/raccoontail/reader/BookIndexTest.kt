package app.raccoontail.reader

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.click
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performTouchInput
import app.raccoontail.data.book.TocEntry
import app.raccoontail.data.reading.Bookmark
import app.raccoontail.design.theme.RaccoonTailTheme
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Link
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w411dp-h891dp")
@RunWith(RobolectricTestRunner::class)
class BookIndexTest {
    @get:Rule
    val compose = createComposeRule()

    private var bookmarks by mutableStateOf(listOf(bookmark(1, 0.09), bookmark(2, 0.46)))
    private var opened: Any? = null

    @Test
    fun `se abre por los capitulos y dice en cual se esta`() {
        show()

        compose.onNodeWithText("Capítulos").assertIsSelected()
        compose.onNodeWithText("Estás aquí", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("23\u00A0%", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Prólogo").performClick()

        assertEquals("Prólogo", (opened as TocEntry).title)
    }

    @Test
    fun `los marcadores dicen el capitulo, el porcentaje y la frase`() {
        show()

        compose.onNodeWithText("Marcadores (2)").performClick().assertIsSelected()

        compose.onNodeWithText("Frase 1").assertIsDisplayed()
        compose.onNodeWithText("9\u00A0%", useUnmergedTree = true).assertIsDisplayed()
        compose.onNodeWithText("Frase 2").performClick()
        assertEquals(bookmarks[1], opened)
    }

    @Test
    fun `borrar uno se puede deshacer`() {
        show()
        compose.onNodeWithText("Marcadores (2)").performClick()

        compose.onNodeWithContentDescription("Borrar marcador: Frase 1").performClick()
        compose.onNodeWithText("Marcadores (1)").assertIsDisplayed()
        compose.onNodeWithText("Marcador borrado").assertIsDisplayed()

        compose.onNodeWithText("Deshacer").performClick()
        compose.onNodeWithText("Marcadores (2)").assertIsDisplayed()
        compose.onNodeWithText("Frase 1").assertIsDisplayed()
    }

    @Test
    fun `sin marcadores explica como se pone uno`() {
        bookmarks = emptyList()
        show()

        compose.onNodeWithText("Marcadores (0)").performClick()

        compose.onNodeWithText("Aún no hay marcadores").assertIsDisplayed()
        compose
            .onNodeWithText("Mientras lees, toca el centro de la página y baja la cinta de arriba.")
            .assertIsDisplayed()
    }

    @Test
    fun `un libro sin indice lo dice y conserva sus marcadores`() {
        show(entries = emptyList())

        compose.onNodeWithText("Este libro no trae índice.").assertIsDisplayed()
        compose.onNodeWithText("Marcadores (2)").performClick()
        compose.onNodeWithText("Frase 1").assertIsDisplayed()
    }

    @Test
    fun `tocar un hueco del indice no llega a la pagina de debajo`() {
        bookmarks = emptyList()
        var pageTaps = 0
        show(onPageTap = { pageTaps++ })
        compose.onNodeWithText("Marcadores (0)").performClick()

        compose.onRoot().performTouchInput { click(Offset(20f, height * 0.9f)) }
        compose.onNodeWithText("La estación de Minami").performTouchInput { click() }

        assertEquals(0, pageTaps)
    }

    private fun show(
        entries: List<TocEntry> = listOf(entry("Prólogo", 0), entry("Capítulo 1", 1)),
        onPageTap: () -> Unit = {}
    ) = compose.setContent {
        RaccoonTailTheme {
            Box(Modifier.fillMaxSize().clickable(onClick = onPageTap))
            BookIndex(
                title = "La estación de Minami",
                inLibrary = null,
                entries = entries,
                currentIndex = if (entries.isEmpty()) null else 1,
                startOf = { it.readingOrderIndex?.let { file -> file * 0.23f } },
                bookmarks = bookmarks,
                chapterOf = { "Capítulo 1" },
                onEntryClick = { opened = it },
                onBookmarkClick = { opened = it },
                onBookmarkDelete = { bookmarks = bookmarks - it },
                onBookmarkRestore = { bookmarks = (bookmarks + it).sortedBy(Bookmark::id) },
                onClose = {}
            )
        }
    }

    private fun entry(title: String, file: Int) =
        TocEntry(title, level = 0, readingOrderIndex = file, link = Link(Url("cap$file.xhtml")!!))

    private fun bookmark(id: Long, progress: Double) = Bookmark(
        id = id,
        locator =
            Locator(
                href = Url("cap1.xhtml")!!,
                mediaType = MediaType.XHTML,
                locations = Locator.Locations(totalProgression = progress)
            ),
        label = "Frase $id",
        createdAt = Instant.fromEpochSeconds(id)
    )
}
