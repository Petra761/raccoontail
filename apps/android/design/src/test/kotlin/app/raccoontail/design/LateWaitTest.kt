package app.raccoontail.design

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.junit4.v2.createComposeRule
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

/** Una espera se enseña al segundo y, una vez a la vista, dura al menos medio. */
@RunWith(RobolectricTestRunner::class)
class LateWaitTest {
    @get:Rule
    val compose = createComposeRule()

    private var isWaiting by mutableStateOf(true)
    private var isShown = false

    @Before
    fun start() {
        compose.mainClock.autoAdvance = false
        compose.setContent { isShown = rememberLateWait(isWaiting) }
    }

    private fun after(millis: Long) {
        compose.mainClock.advanceTimeBy(millis)
        compose.waitForIdle()
    }

    private fun stopWaiting() {
        isWaiting = false
        compose.waitForIdle()
        after(32)
    }

    @Test
    fun `una espera corta no se ve`() {
        after(900)
        assertFalse(isShown)

        stopWaiting()
        after(1_000)

        assertFalse(isShown)
    }

    @Test
    fun `una espera larga se ve al segundo y se quita al acabar`() {
        after(1_100)
        assertTrue(isShown)
        after(2_000)

        stopWaiting()

        assertFalse(isShown)
    }

    @Test
    fun `si acaba nada mas verse aguanta medio segundo`() {
        after(1_100)
        stopWaiting()
        assertTrue(isShown)

        after(600)

        assertFalse(isShown)
    }
}
