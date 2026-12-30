package app.raccoontail.flight

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.material3.Text
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasScrollToIndexAction
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performScrollToIndex
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.entryProvider
import androidx.navigation3.ui.NavDisplay
import app.raccoontail.navigation.sheetEnters
import app.raccoontail.navigation.sheetLeaves
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Con esta densidad, 1 dp es 1 px. */
@Config(qualifiers = "w400dp-h800dp-mdpi")
@RunWith(RobolectricTestRunner::class)
class SeriesEntranceBoxTest {
    @get:Rule
    val compose = createComposeRule(ComposeUiTestConfig(effectContext = AnimationSpeed()))

    /** Como el ajuste de Android: en 0, las animaciones terminan nada más empezar. */
    private class AnimationSpeed : MotionDurationScale {
        override val scaleFactor get() = speed
    }

    private val places = CoverPlaces()
    private val entrance = SeriesEntrance(places)
    private val backStack = mutableStateListOf("estante")

    @After
    fun restoreAnimations() {
        speed = 1f
    }

    @Test
    fun `el tomo se va del estante mientras vuela y vuelve a su sitio`() {
        show()
        val inShelf = checkNotNull(places.find(BOOK))

        compose.mainClock.autoAdvance = false
        open(animates = true)
        frames(6)

        assertTrue(entrance.isFlying)
        assertTrue(inShelf.isHidden)

        frames(40)
        assertFalse(entrance.isFlying)

        compose.runOnIdle {
            entrance.leave(BOOK, animates = true)
            backStack.removeAt(1)
        }
        frames(6)
        assertTrue(checkNotNull(places.find(BOOK)).isHidden)

        frames(40)
        assertFalse(checkNotNull(places.find(BOOK)).isHidden)
        compose.onNodeWithText("Ficha").assertDoesNotExist()
    }

    @Test
    fun `con dos toques en volver el tomo tambien vuelve a su sitio`() {
        show()
        open(animates = true)
        compose.waitForIdle()
        compose.mainClock.autoAdvance = false

        compose.runOnIdle {
            entrance.leave(BOOK, animates = true)
            backStack.removeAt(1)
        }
        frames(6)
        assertTrue(checkNotNull(places.find(BOOK)).isHidden)
        compose.runOnIdle { entrance.leave(BOOK, animates = true) }
        frames(40)

        assertFalse(entrance.isFlying)
        assertFalse(checkNotNull(places.find(BOOK)).isHidden)
    }

    @Test
    fun `sin animaciones la ficha aparece entera`() {
        speed = 0f
        show()
        compose.mainClock.autoAdvance = false

        open(animates = false)
        // Los que tarda la navegación en montar cualquier pantalla.
        frames(3)

        assertFalse(entrance.isFlying)
        compose.onNodeWithText("Ficha").assertIsDisplayed()
        assertFalse(checkNotNull(places.find(BOOK)).isHidden)
    }

    @Test
    fun `al volver el estante sigue por donde iba`() {
        show()
        compose.onNode(hasScrollToIndexAction()).performScrollToIndex(6)
        val before = compose.runOnIdle { places.find(8)?.bounds }

        open(animates = true)
        compose.waitForIdle()
        compose.runOnIdle {
            entrance.leave(BOOK, animates = true)
            backStack.removeAt(1)
        }

        assertEquals(before, compose.runOnIdle { places.find(8)?.bounds })
    }

    private fun frames(count: Int) = repeat(count) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun open(animates: Boolean) = compose.runOnIdle {
        entrance.enter(BOOK, animates)
        backStack += "ficha"
    }

    private fun show() = compose.setContent {
        NavDisplay(
            backStack = backStack,
            onBack = {},
            transitionSpec = { sheetEnters() },
            popTransitionSpec = { sheetLeaves() },
            entryProvider =
                entryProvider {
                    entry("estante") {
                        CompositionLocalProvider(LocalCoverPlaces provides places) {
                            LazyColumn(Modifier.fillMaxSize(), rememberLazyListState()) {
                                items(20) {
                                    Box(Modifier.size(100.dp, 200.dp).coverPlace(it.toLong()))
                                }
                            }
                        }
                    }
                    entry("ficha", metadata = entrance.metadata) {
                        SeriesEntranceBox(entrance, cover = {
                            Box(Modifier.size(132.dp, 198.dp))
                        }) {
                            Box(Modifier.fillMaxSize()) {
                                Box(Modifier.landsHere().size(132.dp, 198.dp))
                                Text("Ficha")
                            }
                        }
                    }
                }
        )
    }

    private companion object {
        const val BOOK = 2L
        var speed = 1f
    }
}
