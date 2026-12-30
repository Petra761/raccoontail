package app.raccoontail.data.series

import android.graphics.Bitmap
import android.graphics.Color
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

// Gráficos de verdad: hay que leer los colores de una imagen.
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class CoverColorsRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val colors = CoverColorsRepository()

    @Test
    fun `da los mismos colores que se guardan para el estante`() = runBlocking {
        val path = cover()
        val database = testDatabase(RuntimeEnvironment.getApplication())
        val dao = database.seriesDao()
        val id = dao.insert(volumeRow(dao.insert(seriesRow()), 1.0).copy(coverPath = path))
        val job = launch { SpineColorRepository(database, CoverColorsRepository()).fillMissing() }
        withTimeout(10.seconds) { while (dao.volume(id)?.spineColor == null) delay(10) }
        job.cancel()
        val saved = checkNotNull(dao.volume(id))
        database.close()

        val found = checkNotNull(colors.colorsOf(path))

        assertEquals(saved.spineColor, found.spine)
        assertNotNull(found.accent)
        assertEquals(saved.accentColor, found.accent)
    }

    @Test
    fun `un archivo danado o borrado no tiene colores`() = runBlocking {
        val damaged = File(folder.root, "rota.jpg").apply { writeText("no es una imagen") }.path

        assertNull(colors.colorsOf(damaged))
        assertNull(colors.colorsOf("/no/existe.jpg"))
    }

    @Test
    fun `recuerda los que ya calculo`() = runBlocking {
        val path = cover()
        val first = colors.colorsOf(path)
        File(path).delete()

        assertEquals(first, colors.colorsOf(path))
    }

    /** Media portada azul y una franja naranja, sobre blanco. */
    private fun cover(): String {
        val bitmap = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        for (x in 0 until 200) {
            for (y in 0 until 120) bitmap.setPixel(x, y, 0xFF1D3A65.toInt())
            for (y in 120 until 160) bitmap.setPixel(x, y, 0xFFD07030.toInt())
        }
        val file = File(folder.root, "portada.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.path
    }
}
