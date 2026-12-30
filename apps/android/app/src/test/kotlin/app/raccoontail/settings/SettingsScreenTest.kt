package app.raccoontail.settings

import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.SemanticsProperties
import androidx.compose.ui.test.SemanticsMatcher
import androidx.compose.ui.test.assertCountEquals
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasClickAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onAllNodesWithText
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.backup.BackupStatus
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.review.IgnoredFile
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.IgnoreReason
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class SettingsScreenTest {
    @get:Rule
    val compose = createComposeRule()

    private val opened = mutableListOf<String>()

    @Test
    fun `cada cajon es un solo boton con su nombre y su cantidad`() {
        show(folders = 2, ignored = 1)

        drawer("Carpetas", "2 carpetas").performClick()
        drawer("Archivos ignorados", "1 archivo").performClick()
        drawer("Respaldo", "Aún no hay ninguno").performClick()

        assertEquals(listOf("carpetas", "ignorados", "respaldo"), opened)
        // Los tres cajones, volver y buscar: nada más se toca.
        compose.onAllNodes(hasClickAction()).assertCountEquals(5)
    }

    @Test
    fun `sin carpetas lo explica y no ofrece buscar`() {
        show(folders = 0, ignored = 0)

        drawer("Carpetas", "Agrega una carpeta para encontrar tus libros").assertExists()
        drawer("Archivos ignorados", "Ninguno").assertExists()
        compose.onAllNodesWithText(SEARCH).assertCountEquals(0)
    }

    @Test
    fun `mientras busca no se puede volver a pedir`() {
        show(folders = 1, ignored = 0, SearchStatus.Searching)

        compose.onNodeWithText(SEARCH).assertIsNotEnabled()
        compose.onNodeWithText("Buscando…").assertExists()
    }

    @Test
    fun `al terminar TalkBack lee cuantos libros nuevos hay`() {
        show(folders = 1, ignored = 0, SearchStatus.Finished(newBookCount = 3))

        compose
            .onNode(
                hasText("3 libros nuevos") and
                    SemanticsMatcher.keyIsDefined(SemanticsProperties.LiveRegion)
            ).assertExists()
    }

    private fun drawer(name: String, status: String) = compose.onNode(
        hasText(name) and hasText(status) and
            SemanticsMatcher.expectValue(SemanticsProperties.Role, Role.Button)
    )

    private fun show(folders: Int, ignored: Int, search: SearchStatus = SearchStatus.NotStarted) =
        compose.setContent {
            RaccoonTailTheme {
                SettingsContent(
                    folders =
                        List(folders) { WatchedFolder(it + 1L, "$it", "LN $it", true, 3, null) },
                    ignored = List(ignored) { IgnoredFile(it + 1L, "a", IgnoreReason.REPLACED) },
                    backup = BackupStatus(last = null),
                    search = search,
                    onBack = {},
                    onFoldersClick = { opened += "carpetas" },
                    onIgnoredClick = { opened += "ignorados" },
                    onBackupClick = { opened += "respaldo" },
                    onSearchNow = {}
                )
            }
        }

    private companion object {
        const val SEARCH = "Buscar libros nuevos ahora"
    }
}
