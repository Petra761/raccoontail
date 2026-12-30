package app.raccoontail.flight

import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Con esta densidad, 1 dp es 1 px. */
@Config(qualifiers = "w400dp-h800dp-mdpi")
@RunWith(RobolectricTestRunner::class)
class CoverPlacesTest {
    @get:Rule
    val compose = createComposeRule()

    private val places = CoverPlaces()

    @Test
    fun `dice donde esta una portada y sigue a la lista cuando se desliza`() {
        val list = LazyListState()
        showList(list)

        assertEquals(Rect(0f, 200f, 100f, 400f), places.find(volumeId = 1)?.bounds)

        compose.runOnIdle { runBlocking { list.scroll { scrollBy(150f) } } }

        assertEquals(Rect(0f, 50f, 100f, 250f), compose.runOnIdle { places.find(1)?.bounds })
    }

    @Test
    fun `la que salio de la pantalla no tiene sitio`() {
        val list = LazyListState()
        showList(list)

        compose.runOnIdle { runBlocking { list.scrollToItem(3) } }

        assertNull(compose.runOnIdle { places.find(1) })
        assertNull(places.find(99))
    }

    @Test
    fun `si el tomo esta dos veces vale la que se toco`() {
        compose.setContent {
            CompositionLocalProvider(LocalCoverPlaces provides places) {
                Column {
                    Box(Modifier.size(100.dp, 200.dp).coverPlace(1))
                    Box(Modifier.size(50.dp, 100.dp).coverPlace(1))
                }
            }
        }

        assertEquals(
            200f,
            compose.runOnIdle {
                places.find(1, near = Offset(20f, 40f))
            }?.bounds?.height
        )
        assertEquals(100f, places.find(1, near = Offset(300f, 250f))?.bounds?.height)
    }

    private fun showList(state: LazyListState) = compose.setContent {
        CompositionLocalProvider(LocalCoverPlaces provides places) {
            LazyColumn(state = state) {
                items(20) { Box(Modifier.size(100.dp, 200.dp).coverPlace(it.toLong())) }
            }
        }
    }
}
