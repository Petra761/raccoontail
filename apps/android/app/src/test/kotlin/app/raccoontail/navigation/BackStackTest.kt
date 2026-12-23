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
    fun `una pantalla que se cierra sola no cierra la que tiene encima`() {
        val group = ReviewGroupRoute(listOf(1))
        val backStack = mutableListOf<NavKey>(MainRoute, ReviewRoute, group, ReaderRoute("a"))

        backStack.close(group)
        backStack.close(group)

        assertEquals(listOf(MainRoute, ReviewRoute, ReaderRoute("a")), backStack)
    }
}
