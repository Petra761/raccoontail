package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey
import org.junit.Assert.assertEquals
import org.junit.Test

class DrawersTest {
    private val backStack = mutableListOf<NavKey>(MainRoute, SettingsRoute)

    @Test
    fun `al volver a Ajustes las carpetas regresan a su cajon`() {
        val drawers = Drawers(backStack) { true }
        drawers.openFolders(emptyList())
        assertEquals(listOf(MainRoute, SettingsRoute, FoldersRoute), backStack)

        drawers.close(FoldersRoute)

        assertEquals(listOf(MainRoute, SettingsRoute), backStack)
        assertEquals(true, drawers.folders.isFlying)
    }

    @Test
    fun `desde el inicio no hay cajon al que volver`() {
        backStack.remove(SettingsRoute)
        val drawers = Drawers(backStack) { true }
        drawers.openFolders()

        drawers.close(FoldersRoute)

        assertEquals(listOf<NavKey>(MainRoute), backStack)
        assertEquals(false, drawers.folders.isFlying)
    }

    @Test
    fun `sin animaciones nada vuela`() {
        val drawers = Drawers(backStack) { false }
        drawers.openIgnored(emptyList())

        drawers.close(IgnoredFilesRoute)

        assertEquals(false, drawers.ignored.isFlying)
    }
}
