package app.raccoontail.identify

import androidx.compose.runtime.SideEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.series.CoverColors
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

private val Own = CoverColors(spine = 0x2F8F7F, accent = null)
private val Catalog = CoverColors(spine = 0xB8436A, accent = null)

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class IdentifyDetailsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `elegir la portada del catalogo cambia lo que se guarda y los colores`() {
        var background = Color.Unspecified
        val saved = mutableListOf<IdentifyForm>()
        compose.setContent {
            RaccoonTailTheme {
                IdentifyDetailsContent(
                    state = state(fileCover = "/own.jpg"),
                    entryId = 7,
                    onBack = {},
                    onSave = { saved += it },
                    frame = { content ->
                        val current = LocalBookColors.current.background
                        SideEffect { background = current }
                        content()
                    }
                )
            }
        }
        compose.onNodeWithText("Del archivo").assertIsSelected()
        val before = compose.runOnIdle { background }

        compose.onNodeWithText("Del catálogo").performClick()

        compose.onNodeWithText("Del catálogo").assertIsSelected()
        compose.onNodeWithText("Del archivo").assertIsNotSelected()
        assertNotEquals(before, compose.runOnIdle { background })
        compose.onNodeWithText("Guardar").performClick()
        assertEquals(CoverChoice.CATALOG, saved.single().cover)
    }

    @Test
    fun `los colores son los de la portada elegida`() {
        val both = state(fileCover = "/own.jpg")

        assertEquals(Own, both.colors(CoverChoice.FILE))
        assertEquals(Catalog, both.colors(CoverChoice.CATALOG))
    }

    @Test
    fun `sin portada propia no hay nada que elegir`() {
        val state = state(fileCover = null)

        assertFalse(state.hasCoverChoice)
        assertEquals(emptyList<SubjectCover>(), state.ownCovers)
        assertEquals(Catalog, state.colors(cover = null))
    }

    @Test
    fun `sin ninguna portada, los colores son los de la app`() {
        val state = IdentifyDetailsState(subject = subject(path = null))

        assertNull(state.colors(cover = null))
    }

    private fun subject(path: String?) = IdentifySubject(
        title = "Siete paraguas",
        kind = SeriesKind.LIGHT_NOVEL,
        fileNames = listOf("7paraguas.epub"),
        covers = listOf(SubjectCover(1, path))
    )

    private fun state(fileCover: String?) = IdentifyDetailsState(
        subject = subject(path = fileCover ?: "/proposed.jpg"),
        details =
            IdentifyDetails(
                saved =
                    SavedWork(
                        id = 7,
                        work =
                            CatalogWork(
                                source = CatalogSource.ANILIST,
                                externalId = "1",
                                kind = SeriesKind.LIGHT_NOVEL,
                                titles = listOf(CatalogTitle("Nanatsu no Kasa", TitleType.ROMAJI))
                            ),
                        coverPath = "/catalog.jpg"
                    ),
                books = listOf(BookToIdentify(1, "7paraguas.epub", volumeNumber = 1.0)),
                shelf = emptyList(),
                currentTitle = "Siete paraguas",
                keepTitle = false,
                fileCover = fileCover
            ),
        ownColors = Own.takeIf { fileCover != null },
        catalogColors = Catalog
    )
}
