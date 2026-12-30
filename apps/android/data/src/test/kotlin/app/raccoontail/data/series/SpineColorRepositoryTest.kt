package app.raccoontail.data.series

import android.graphics.Bitmap
import android.graphics.Color
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.domain.PAPER_SPINE
import java.io.File
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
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
class SpineColorRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val dao = database.seriesDao()
    private val spines = SpineColorRepository(database, CoverColorsRepository())

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `los tomos del estante reciben su color, tambien los que llegan despues`() = runBlocking {
        val seriesId = dao.insert(seriesRow())
        val blue = dao.insert(volumeRow(seriesId, 1.0).copy(coverPath = cover("a", 0xFF1D3A65)))
        val withoutCover = dao.insert(volumeRow(seriesId, 2.0))
        val job = launch { spines.fillMissing() }

        assertColor(0x1D3A65, waitForColor(blue))
        assertEquals(PAPER_SPINE, waitForColor(withoutCover))

        val red = dao.insert(volumeRow(seriesId, 3.0).copy(coverPath = cover("b", 0xFF7A1E2E)))
        assertColor(0x7A1E2E, waitForColor(red))
        job.cancel()
    }

    @Test
    fun `guarda a la vez el color del lomo y el segundo color`() = runBlocking {
        val seriesId = dao.insert(seriesRow())
        val twoColors = cover("a", 0xFF1D3A65, second = 0xFFD07030)
        val both = dao.insert(volumeRow(seriesId, 1.0).copy(coverPath = twoColors))
        val one = dao.insert(volumeRow(seriesId, 2.0).copy(coverPath = cover("b", 0xFF1D3A65)))
        val job = launch { spines.fillMissing() }

        assertColor(0x1D3A65, waitForColor(both))
        assertColor(0xD07030, checkNotNull(dao.volume(both)?.accentColor))
        waitForColor(one)
        assertEquals(null, dao.volume(one)?.accentColor)
        job.cancel()
    }

    @Test
    fun `cambiar la portada lo calcula otra vez`() = runBlocking {
        val seriesId = dao.insert(seriesRow())
        val id = dao.insert(volumeRow(seriesId, 1.0).copy(coverPath = cover("a", 0xFF1D3A65)))
        val job = launch { spines.fillMissing() }
        waitForColor(id)

        dao.update(
            checkNotNull(dao.volume(id)).copy(coverPath = cover("b", 0xFF7A1E2E), spineColor = null)
        )

        assertColor(0x7A1E2E, waitForColor(id))
        job.cancel()
    }

    @Test
    fun `una portada danada o borrada deja el lomo crema`() = runBlocking {
        val seriesId = dao.insert(seriesRow())
        val broken = File(folder.root, "rota.jpg").apply { writeText("no es una imagen") }.path
        val damaged = dao.insert(volumeRow(seriesId, 1.0).copy(coverPath = broken))
        val missing = dao.insert(volumeRow(seriesId, 2.0).copy(coverPath = "/no/existe.jpg"))
        val job = launch { spines.fillMissing() }

        // Queda guardado: no se vuelve a intentar.
        assertEquals(PAPER_SPINE, waitForColor(damaged))
        assertEquals(PAPER_SPINE, waitForColor(missing))
        job.cancel()
    }

    @Test
    fun `si la portada cambia mientras se calcula no se guarda el color de la anterior`() =
        runBlocking {
            val id = dao.insert(volumeRow(dao.insert(seriesRow()), 1.0).copy(coverPath = "/b.jpg"))

            dao.saveSpineColor(id, "/a.jpg", 0x1D3A65, accent = null)

            assertEquals(null, dao.volume(id)?.spineColor)
        }

    private suspend fun waitForColor(volumeId: Long): Int = withTimeout(10.seconds) {
        while (dao.volume(volumeId)?.spineColor == null) delay(10)
        checkNotNull(dao.volume(volumeId)?.spineColor)
    }

    /** Reducir los colores de la imagen los mueve un poco. */
    private fun assertColor(expected: Int, actual: Int) {
        for (shift in listOf(16, 8, 0)) {
            val difference = ((expected shr shift) and 0xFF) - ((actual shr shift) and 0xFF)
            assertEquals("%06X".format(actual), 0.0, difference.toDouble(), 8.0)
        }
    }

    /** Una portada blanca con una franja de [color] y, debajo, otra menor de [second]. */
    private fun cover(name: String, color: Long, second: Long = 0xFFFFFFFF): String {
        val bitmap = Bitmap.createBitmap(200, 300, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(Color.WHITE)
        for (x in 0 until 200) for (y in 0 until 120) bitmap.setPixel(x, y, color.toInt())
        for (x in 0 until 200) for (y in 120 until 160) bitmap.setPixel(x, y, second.toInt())
        val file = File(folder.root, "$name.png")
        file.outputStream().use { bitmap.compress(Bitmap.CompressFormat.PNG, 100, it) }
        return file.path
    }
}
