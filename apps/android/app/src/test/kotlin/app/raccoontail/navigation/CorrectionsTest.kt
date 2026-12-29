package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey
import app.raccoontail.flight.LastTouch
import org.junit.Assert.assertEquals
import org.junit.Test

private val Books = listOf(1L, 2L)
private val Search = IdentifyRoute(Books)
private val Edit = EditBooksRoute(Books)

class CorrectionsTest {
    private val backStack = mutableListOf<NavKey>(MainRoute, ReviewRoute)
    private val corrections = Corrections(backStack, LastTouch()) { true }

    @Test
    fun `al guardar se vuelve a donde se empezo a corregir`() {
        corrections.openGroup(Books)
        corrections.identify(Search)
        corrections.choose(Search, entryId = 7, books = Books)

        corrections.finish()

        assertEquals(listOf(MainRoute, ReviewRoute, ReviewGroupRoute(Books)), backStack)
        assertEquals("los libros vuelven a su grupo", true, corrections.details.isFlying)
    }

    @Test
    fun `de buscar a completar a mano y de vuelta no se apilan pantallas`() {
        corrections.editByHand(Books)
        corrections.identify(Search)
        corrections.editByHand(Books)

        assertEquals(listOf(MainRoute, ReviewRoute, Edit), backStack)
        assertEquals(true, corrections.search.isFlying)
    }

    @Test
    fun `los tomos del estante no vuelan a la revision, donde serian otros libros`() {
        val series = IdentifyRoute(seriesId = 1)
        corrections.identify(series)

        corrections.close(series)

        assertEquals(listOf(MainRoute, ReviewRoute), backStack)
        assertEquals(false, corrections.search.isFlying)
    }

    @Test
    fun `una pantalla que se cierra sola no se lleva la de encima`() {
        corrections.identify(Search)
        corrections.choose(Search, entryId = 7, books = Books)

        corrections.close(Search)

        val details = IdentifyDetailsRoute(Search, 7)
        assertEquals(listOf(MainRoute, ReviewRoute, details), backStack)
        assertEquals(false, corrections.details.isFlying)
    }

    @Test
    fun `sin animaciones nada vuela`() {
        val still = Corrections(backStack, LastTouch()) { false }
        still.identify(Search)

        still.close(Search)

        assertEquals(false, still.search.isFlying)
    }
}
