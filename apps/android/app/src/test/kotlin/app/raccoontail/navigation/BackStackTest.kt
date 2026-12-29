package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class BackStackTest {
    @Test
    fun `un libro de otra app ocupa el lugar del que se leia`() {
        val backStack = mutableListOf<NavKey>(MainRoute, SeriesRoute(1), ReaderRoute("a"))

        backStack.openInsteadOfCurrentBook(ReaderRoute("b"))

        assertEquals(listOf(MainRoute, SeriesRoute(1), ReaderRoute("b")), backStack)
    }

    @Test
    fun `abrir el libro que ya se lee no lo cierra`() {
        val reading = ReaderRoute("a")
        val backStack = mutableListOf<NavKey>(MainRoute, reading)

        backStack.openInsteadOfCurrentBook(ReaderRoute("a"))

        assertEquals(listOf(MainRoute, reading), backStack)
    }

    @Test
    fun `empezar el tomo que sigue cierra el fin del anterior`() {
        val backStack =
            mutableListOf(MainRoute, SeriesRoute(1), ReaderRoute("2"), EndOfVolumeRoute(2))

        backStack.openInsteadOfCurrentBook(ReaderRoute("3"))

        assertEquals(listOf(MainRoute, SeriesRoute(1), ReaderRoute("3")), backStack)
    }

    @Test
    fun `atras desde el fin del tomo vuelve al libro`() {
        val backStack = mutableListOf(MainRoute, ReaderRoute("2"), EndOfVolumeRoute(2))

        backStack.goBack()

        assertEquals(listOf(MainRoute, ReaderRoute("2")), backStack)
    }

    @Test
    fun `una pantalla que se cierra sola no cierra la que tiene encima`() {
        val group = ReviewGroupRoute(listOf(1))
        val backStack = mutableListOf<NavKey>(MainRoute, ReviewRoute, group, ReaderRoute("a"))

        backStack.close(group)
        backStack.close(group)

        assertEquals(listOf(MainRoute, ReviewRoute, ReaderRoute("a")), backStack)
    }

    @Test
    fun `ir y volver entre buscar y completar a mano no apila pantallas`() {
        val search = IdentifyRoute(fileIds = listOf(1))
        val edit = EditBooksRoute(listOf(1))
        val backStack = mutableListOf<NavKey>(MainRoute, ReviewRoute, search)

        backStack.openOrReturnTo(edit)
        assertEquals(listOf(MainRoute, ReviewRoute, search, edit), backStack)

        backStack.openOrReturnTo(search)
        assertEquals(listOf(MainRoute, ReviewRoute, search), backStack)
    }

    @Test
    fun `al guardar se cierran todas las pantallas de corregir`() {
        val search = IdentifyRoute(fileIds = listOf(1))
        val backStack =
            mutableListOf(
                MainRoute,
                ReviewRoute,
                EditBooksRoute(listOf(1)),
                search,
                IdentifyDetailsRoute(search, entryId = 5)
            )

        backStack.closeCorrection()

        assertEquals(listOf(MainRoute, ReviewRoute), backStack)
    }

    @Test
    fun `si la serie se une a otra se queda abierta la que queda`() {
        val backStack = mutableListOf<NavKey>(MainRoute, SeriesRoute(1))

        backStack.replaceSeries(oldId = 1, newId = 2)

        assertEquals(listOf(MainRoute, SeriesRoute(2)), backStack)
    }
}
