package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SeriesTest {
    @Test
    fun `los tomos se ordenan por numero y los que no tienen van al final`() {
        val series = series(volume(3.0), volume(null), volume(1.0), volume(1.5))

        assertEquals(listOf(1.0, 1.5, 3.0, null), series.orderedVolumes.map { it.number })
    }

    @Test
    fun `el siguiente es el de numero mayor mas cercano`() {
        // Hay dos tomos 1: ninguno es el siguiente del otro.
        val series = series(volume(3.0), volume(1.0), volume(1.0), volume(4.0))

        assertEquals(3.0, series.volumeAfter(series.volumes[1])?.number)
    }

    @Test
    fun `el ultimo tomo y los que no tienen numero no tienen siguiente`() {
        val series = series(volume(1.0), volume(2.0), volume(null))

        assertNull(series.volumeAfter(series.volumes[1]))
        assertNull(series.volumeAfter(series.volumes[2]))
    }

    @Test
    fun `un libro suelto es una serie con un solo tomo sin numero`() {
        assertTrue(series(volume(null)).isStandalone)

        assertFalse(series(volume(1.0)).isStandalone)
        assertFalse(series(volume(null), volume(null)).isStandalone)
    }
}
