package app.raccoontail.shelf

import androidx.compose.ui.test.junit4.v2.createComposeRule
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(qualifiers = "es")
class ShelfTextsTest {
    @get:Rule
    val compose = createComposeRule()

    @Test
    fun `solo un tomo pendiente sin avance dice que esta sin empezar`() {
        var pending = ""
        var reading = ""
        compose.setContent {
            pending = progressText(volume(ReadingStatus.PENDING))
            reading = progressText(volume(ReadingStatus.READING))
        }
        compose.waitForIdle()

        assertEquals("Sin empezar", pending)
        assertEquals("0", reading.filter { it.isDigit() })
    }

    private fun volume(status: ReadingStatus) =
        ShelfVolume(id = 1, number = 1.0, coverPath = null, files = emptyList(), status = status)
}
