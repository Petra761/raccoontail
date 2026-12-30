package app.raccoontail.main

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsOff
import androidx.compose.ui.test.assertIsOn
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.getUnclippedBoundsInRoot
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.isToggleable
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.data.series.ShelfSettings
import app.raccoontail.data.series.ShelfView
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.KindFilter
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfFilters
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.shelf.ShelfActions
import app.raccoontail.shelf.ShelfOptions
import app.raccoontail.shelf.previewShelf
import app.raccoontail.shelf.shelfUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h2000dp")
@RunWith(RobolectricTestRunner::class)
class MainScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private var settings by mutableStateOf(ShelfSettings())
    private var filters by mutableStateOf(ShelfFilters())
    private var content by mutableStateOf<MainContent>(MainContent.Library())
    private var isReviewOpen = false
    private var areFoldersOpen = false

    @Test
    fun `la solapa de filtros anuncia cuantos hay`() {
        show()
        compose.onNodeWithContentDescription("Filtrar").assertExists()

        filters = ShelfFilters(onlyFavorites = true, statuses = setOf(ReadingStatus.READING))

        compose.onNodeWithContentDescription("Filtrar, 2 filtros puestos").assertExists()
    }

    @Test
    fun `la solapa de la vista dice cual esta puesta`() {
        show()
        compose.onNodeWithContentDescription("Vista y orden: Por serie").assertExists()

        settings = settings.copy(view = ShelfView.COVERS)

        compose.onNodeWithContentDescription("Vista y orden: Portadas").assertExists()
    }

    @Test
    fun `quitar un papelito quita solo ese filtro`() {
        filters =
            ShelfFilters(
                onlyFavorites = true,
                kinds = setOf(KindFilter.LIGHT_NOVEL),
                statuses = setOf(ReadingStatus.READING)
            )
        show()

        compose.onNodeWithContentDescription("Quitar Leyendo").performClick()

        assertEquals(
            ShelfFilters(onlyFavorites = true, kinds = setOf(KindFilter.LIGHT_NOVEL)),
            filters
        )
    }

    @Test
    fun `la vista y el orden se eligen entre opciones`() {
        show()
        compose.onNodeWithContentDescription("Vista y orden: Por serie").performClick()
        compose.onNodeWithText("Por serie").assertIsSelected()
        compose.onNodeWithText("Última actividad").assertIsSelected()
        compose.onNodeWithText("Lomos en los leídos").assertIsOn()

        compose.onNodeWithText("Lista").performClick()

        compose.onNodeWithText("Lista").assertIsSelected()
        compose.onNodeWithText("Por serie").assertIsNotSelected()
        assertEquals(ShelfView.LIST, settings.view)
        // Las demás vistas nunca llevan lomos.
        compose.onNodeWithText("Lomos en los leídos").assertDoesNotExist()
    }

    @Test
    fun `se pueden marcar varios filtros a la vez`() {
        show()
        compose.onNodeWithContentDescription("Filtrar").performClick()
        option("Pendiente").assertIsOff()

        option("Pendiente").performClick()
        option("Leyendo").performClick()

        option("Pendiente").assertIsOn()
        option("Leyendo").assertIsOn()
        assertEquals(setOf(ReadingStatus.PENDING, ReadingStatus.READING), filters.statuses)

        compose.onNodeWithText("Quitar filtros").performClick()

        assertEquals(ShelfFilters(), filters)
    }

    @Test
    fun `sin series el estante dice como llenarlo`() {
        show(series = emptyList())

        compose
            .onNodeWithText("Tus series aparecerán aquí cuando apruebes los libros nuevos.")
            .assertExists()
        compose.onNodeWithContentDescription("Filtrar").assertDoesNotExist()
    }

    @Test
    fun `sin resultados se pueden quitar los filtros`() {
        filters = ShelfFilters(kinds = setOf(KindFilter.OTHER))
        show()
        compose.onNodeWithText("Ninguna serie cumple estos filtros.").assertExists()

        compose.onNodeWithText("Quitar filtros").performClick()

        assertEquals(ShelfFilters(), filters)
    }

    @Test
    fun `un estante recuperado pide elegir las carpetas`() {
        content = MainContent.Library(missingVolumeCount = 42)
        show()

        compose
            .onNodeWithText("Elige tus carpetas: faltan los archivos de 42 tomos")
            .performClick()

        assertTrue(areFoldersOpen)
        compose.onNodeWithText("Tu estante").assertExists()
    }

    @Test
    fun `la carpeta sin acceso va antes que los libros nuevos`() {
        content = MainContent.Library(newBookCount = 3, folderWithoutAccess = "Novelas")
        show()

        val access = compose.onNodeWithText("Novelas", substring = true).getUnclippedBoundsInRoot()
        val review = compose.onNodeWithText("3 libros", substring = true).getUnclippedBoundsInRoot()

        assertTrue(access.bottom <= review.top)
    }

    @Test
    fun `al acabar la primera revision espera al aviso y se quita de en medio`() {
        content = MainContent.FirstScan("Novelas", done = 20, total = 20)
        show(series = emptyList())
        compose.waitForIdle()

        // Primero termina la revisión y, un poco después, se sabe cuántos hay.
        content = MainContent.Library()
        compose.waitForIdle()
        content = MainContent.Library(newBookCount = 20)

        compose.onNodeWithText("Revisando", substring = true).assertDoesNotExist()
        compose.onNodeWithText("20 libros nuevos para revisar").performClick()
        assertTrue(isReviewOpen)
    }

    /** Una opción de la hoja, y no el mismo texto en el estante de detrás. */
    private fun option(name: String) = compose.onNode(hasText(name) and isToggleable())

    private fun show(series: List<ShelfSeries> = previewShelf()) = compose.setContent {
        RaccoonTailTheme {
            MainScreen(
                content = content,
                shelf = shelfUiState(series, settings, filters),
                shelfActions = ShelfActions({ _, _ -> }, { _, _ -> }, {}),
                shelfOptions =
                    ShelfOptions(
                        onView = { settings = settings.copy(view = it) },
                        onOrder = { settings = settings.copy(order = it) },
                        onShowSpines = { settings = settings.copy(showSpines = it) },
                        onFilters = { filters = it }
                    ),
                snackbar = remember { SnackbarHostState() },
                onChooseFolderClick = {},
                onUseBackupClick = {},
                onFoldersClick = { areFoldersOpen = true },
                onSearchClick = {},
                onSettingsClick = {},
                onReviewClick = { isReviewOpen = true }
            )
        }
    }
}
