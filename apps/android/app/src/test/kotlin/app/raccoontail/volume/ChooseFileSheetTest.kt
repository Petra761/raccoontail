package app.raccoontail.volume

import androidx.compose.ui.test.assertIsNotSelected
import androidx.compose.ui.test.assertIsSelected
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class ChooseFileSheetTest {
    @get:Rule
    val compose = createComposeRule()

    private val read = mutableListOf<Long>()

    @Test
    fun `cada archivo dice su idioma y por donde va`() {
        show(file(1, "en", "uno.epub"), file(2, "es", "dos.epub", 0.45), suggested = 2)

        compose.onNodeWithText("Español").assertIsSelected()
        compose.onNodeWithText("Inglés").assertIsNotSelected()
        compose.onNodeWithText("EPUB · 45", substring = true).assertExists()
        compose.onNodeWithText("EPUB · sin empezar").assertExists()

        compose.onNodeWithText("Inglés").performClick()
        compose.onNodeWithText("Leer").performClick()

        assertEquals(listOf(1L), read)
    }

    @Test
    fun `dos del mismo idioma se distinguen por el nombre del archivo`() {
        show(file(1, "es", "uno.epub"), file(2, "es", "dos.epub"), suggested = 1)

        compose.onNodeWithText("uno.epub").assertIsSelected()
        compose.onNodeWithText("dos.epub").assertIsNotSelected()
        compose.onNodeWithText("Español").assertDoesNotExist()
    }

    private fun show(vararg files: ShelfFile, suggested: Long) {
        val dialog =
            VolumeDialog.ChooseFile(
                volume = ShelfVolume(1, 2.0, files.toList()),
                files = files.toList(),
                suggested = files.first { it.fileId == suggested }
            )
        compose.setContent {
            RaccoonTailTheme { ChooseFileSheet(dialog, onRead = { read += it.fileId }, {}) }
        }
    }

    private fun file(id: Long, language: String, name: String, progression: Double? = null) =
        ShelfFile(
            fileId = id,
            uri = "content://$id",
            fileName = name,
            language = language,
            isMissing = false,
            progression = progression,
            lastReadAt = null,
            bookmarkCount = 0
        )
}
