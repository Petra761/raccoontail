package app.raccoontail.flight

import androidx.compose.ui.geometry.Rect
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesEntranceTest {
    private val from = Rect(20f, 500f, 70f, 575f)
    private val to = Rect(50f, 90f, 182f, 288f)

    @Test
    fun `el tomo sale de su sitio y acaba en el de la ficha`() {
        assertEquals(from, coverRect(from, to, progress = 0f, lift = 16f))
        assertEquals(to, coverRect(from, to, progress = LANDED, lift = 16f))
        assertEquals(to, coverRect(from, to, progress = 1f, lift = 16f))
    }

    @Test
    fun `a medio camino se adelanta y se ve mayor`() {
        val halfway = coverRect(from, to, progress = LANDED / 2, lift = 16f)

        assertTrue(halfway.width > (from.width + to.width) / 2)
        assertTrue(halfway.top < (from.top + to.top) / 2)
    }

    @Test
    fun `cada parte de la entrada tiene su momento`() {
        assertEquals(0f, part(0.3f, from = 0.5f, to = 0.7f))
        assertEquals(0.5f, part(0.6f, from = 0.5f, to = 0.7f), 0.001f)
        assertEquals(1f, part(0.9f, from = 0.5f, to = 0.7f))
    }
}
