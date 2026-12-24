package app.raccoontail.domain

import app.raccoontail.domain.ReadingStatus.FINISHED
import app.raccoontail.domain.ReadingStatus.READING
import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ShelfTest {
    @Test
    fun `el siguiente es el de numero mayor mas cercano`() {
        // Hay dos tomos 1: ninguno es el siguiente del otro.
        val series = series(volume(1.0), volume(1.0), volume(3.0), volume(4.0))

        assertEquals(3.0, series.volumeAfter(series.volumes[0])?.number)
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

    @Test
    fun `el tomo que sigue es el siguiente al que se lee`() {
        val series = series(volume(1.0, FINISHED), volume(2.0, READING), volume(3.0))

        assertEquals(2.0, series.currentVolume.number)
        assertEquals(3.0, series.upNext?.number)
    }

    @Test
    fun `sin nada en lectura sigue el que va tras el ultimo terminado`() {
        val series = series(volume(1.0), volume(2.0, FINISHED), volume(3.0), volume(4.0))

        assertEquals(3.0, series.upNext?.number)
        assertEquals(3.0, series.currentVolume.number)
    }

    @Test
    fun `una serie sin empezar no tiene siguiente`() {
        val series = series(volume(1.0), volume(2.0))

        assertNull(series.upNext)
        assertEquals(1.0, series.currentVolume.number)
    }

    @Test
    fun `una serie terminada se queda en su ultimo tomo`() {
        val series = series(volume(1.0, FINISHED), volume(2.0, FINISHED))

        assertNull(series.upNext)
        assertEquals(2.0, series.currentVolume.number)
    }

    @Test
    fun `si solo falta un tomo anterior ese es el actual`() {
        val series = series(volume(1.0, FINISHED), volume(2.0), volume(3.0, FINISHED))

        assertEquals(2.0, series.currentVolume.number)
    }

    @Test
    fun `una serie con un tomo terminado y otro pendiente esta en lectura`() {
        assertEquals(READING, series(volume(1.0, FINISHED), volume(2.0)).status)
        assertEquals(ReadingStatus.PENDING, series(volume(1.0), volume(2.0)).status)
        assertEquals(FINISHED, series(volume(1.0, FINISHED)).status)
    }

    @Test
    fun `la ultima actividad es la lectura o el tomo agregado mas reciente`() {
        val series =
            series(volume(1.0, READING, readAt = 20, addedAt = 1), volume(2.0, addedAt = 30))

        assertEquals(Instant.fromEpochSeconds(30), series.lastActivityAt)
    }

    @Test
    fun `se abre el ultimo archivo leido`() {
        val volume = volumeWith(shelfFile(1, "es"), shelfFile(2, "en", readAt = 5), lastRead = 2)

        assertEquals(2L, (volume.toOpen() as VolumeToOpen.Open).file.fileId)
    }

    @Test
    fun `con varios archivos sin leer se elige y se sugiere el espanol`() {
        val volume = volumeWith(shelfFile(1, "en"), shelfFile(2, "es-MX"))

        val choice = volume.toOpen() as VolumeToOpen.Choose

        assertEquals(listOf(1L, 2L), choice.files.map { it.fileId })
        assertEquals(2L, choice.suggested.fileId)
    }

    @Test
    fun `sin archivo en espanol se sugiere el primero`() {
        val volume = volumeWith(shelfFile(1, "en"), shelfFile(2, null))

        assertEquals(1L, (volume.toOpen() as VolumeToOpen.Choose).suggested.fileId)
    }

    @Test
    fun `con un idioma perdido se abre el otro`() {
        val volume =
            volumeWith(
                shelfFile(1, "es", readAt = 5, isMissing = true),
                shelfFile(2, "en"),
                lastRead = 1
            )

        assertEquals(2L, (volume.toOpen() as VolumeToOpen.Open).file.fileId)
    }

    @Test
    fun `sin archivos disponibles se avisa`() {
        val volume = volumeWith(shelfFile(1, isMissing = true))

        assertEquals(listOf(1L), (volume.toOpen() as VolumeToOpen.Missing).files.map { it.fileId })
    }

    private fun volumeWith(vararg files: ShelfFile, lastRead: Long? = null) =
        ShelfVolume(id = 1, number = 1.0, files = files.toList(), lastReadFileId = lastRead)
}
