package app.raccoontail.identify

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performImeAction
import androidx.compose.ui.test.performTextReplacement
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import app.raccoontail.importing.SearchOutcome
import app.raccoontail.importing.SearchProblem
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class IdentifySearchScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var results by mutableStateOf(IdentifyResults(isSearching = true))
    private val searches = mutableListOf<Pair<String, SeriesKind>>()
    private val chosen = mutableListOf<Long>()

    @Test
    fun `mientras busca lo dice, y despues enseña las obras`() {
        show()
        compose.onNodeWithText("Buscando…").assertIsDisplayed()

        results = found(listOf(work))
        compose.waitForIdle()

        compose.onNodeWithText("Buscando…").assertDoesNotExist()
        compose.onNodeWithText("Seven Umbrellas", substring = true).performClick()
        assertEquals(listOf(work.id), chosen)
    }

    @Test
    fun `sin resultados propone otros nombres y completar a mano`() {
        results = found(emptyList())
        show()

        compose.onNodeWithText("Nada con ese nombre", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Completar a mano").assertIsDisplayed()
    }

    @Test
    fun `sin conexion lo dice y no afirma que no hay nada`() {
        results = found(emptyList(), SearchProblem.OFFLINE)
        show()

        compose.onNodeWithText("Sin conexión", substring = true).assertIsDisplayed()
        compose.onNodeWithText("Nada con ese nombre", substring = true).assertDoesNotExist()
    }

    @Test
    fun `cambiar de tipo busca otra vez lo escrito`() {
        show()
        compose.onNodeWithText("Light novel").assertIsSelected()

        compose.onNodeWithContentDescription("Título").performTextReplacement("Kasa")
        compose.onNodeWithText("Manga").performClick()
        compose.onNodeWithText("Manga").assertIsSelected()
        compose.onNodeWithContentDescription("Título").performImeAction()

        assertEquals(List(2) { "Kasa" to SeriesKind.MANGA }, searches)
    }

    @Test
    fun `algo del estante no se completa a mano`() {
        results = found(emptyList())
        show(onEditByHand = null)

        compose.onNode(hasText("Completar a mano")).assertDoesNotExist()
    }

    private val work =
        SavedWork(
            id = 7,
            work =
                CatalogWork(
                    source = CatalogSource.ANILIST,
                    externalId = "1",
                    kind = SeriesKind.LIGHT_NOVEL,
                    titles =
                        listOf(
                            CatalogTitle("Nanatsu no Kasa", TitleType.ROMAJI),
                            CatalogTitle("Seven Umbrellas", TitleType.ENGLISH)
                        )
                ),
            coverPath = null
        )

    private fun found(works: List<SavedWork>, problem: SearchProblem? = null) =
        IdentifyResults(outcome = SearchOutcome(works, problem))

    private fun show(onEditByHand: (() -> Unit)? = {}) = compose.setContent {
        RaccoonTailTheme {
            IdentifySearchContent(
                subject =
                    IdentifySubject(
                        title = "Siete paraguas",
                        kind = SeriesKind.LIGHT_NOVEL,
                        fileNames = listOf("7paraguas.epub"),
                        covers = listOf(SubjectCover(1, path = null))
                    ),
                results = results,
                onBack = {},
                onSearch = { text, kind -> searches += text to kind },
                onWorkClick = { chosen += it },
                onEditByHand = onEditByHand
            )
        }
    }
}
