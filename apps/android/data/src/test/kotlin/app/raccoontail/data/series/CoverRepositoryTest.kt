package app.raccoontail.data.series

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.Color
import android.net.Uri
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.data.review.CoverFiles
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class CoverRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val files = CoverFiles(context)
    private val catalog = CatalogRepository(database, files, Clock.System)
    private val clock = TestClock()
    private val covers = CoverRepository(database, files, clock)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `ofrece la de cada archivo, la del catalogo y la del usuario`() = runBlocking {
        val work = catalog.save(listOf(MAKEINE)).single()
        val volumeId = addVolume(catalogEntryId = work.id)
        val spanish = addFile(volumeId, "es", cover = true)
        addFile(volumeId, "en", cover = false)
        val image = checkNotNull(covers.chooseImage(volumeId, photo())).let { coverOf(volumeId) }

        val options = checkNotNull(covers.options(volumeId))

        assertEquals(listOf(spanish), options.files.map { it.path })
        assertEquals("es", options.files.single().language)
        assertEquals(work.id, options.catalog?.id)
        assertEquals(image, options.user)
        assertEquals(image, options.current)
    }

    @Test
    fun `sin catalogo ni imagen propia solo ofrece la del archivo`() = runBlocking {
        val volumeId = addVolume()
        addFile(volumeId, "es", cover = true)

        val options = checkNotNull(covers.options(volumeId))

        assertNull(options.catalog)
        assertNull(options.user)
        assertNull(covers.options(volumeId = 99))
    }

    @Test
    fun `elegir una la guarda con su origen y borra el color del lomo`() = runBlocking {
        val volumeId = addVolume { it.copy(coverPath = "/a.jpg", spineColor = 0x123456) }

        covers.choose(volumeId, "/b.jpg", CoverSource.CATALOG)

        val volume = volume(volumeId)
        assertEquals("/b.jpg", volume.coverPath)
        assertEquals(CoverSource.CATALOG, volume.coverSource)
        assertNull(volume.spineColor)
    }

    @Test
    fun `elegir la que ya tiene no cambia nada`() = runBlocking {
        val volumeId = addVolume { it.copy(coverPath = "/a.jpg", spineColor = 0x123456) }

        assertNull(covers.choose(volumeId, "/a.jpg", CoverSource.FILE))

        assertEquals(0x123456, volume(volumeId).spineColor)
    }

    @Test
    fun `una foto enorme se guarda reducida y con su origen`() = runBlocking {
        val volumeId = addVolume()

        covers.chooseImage(volumeId, photo(width = 2400, height = 3600))

        assertEquals(CoverSource.USER, volume(volumeId).coverSource)
        val saved = BitmapFactory.decodeFile(coverOf(volumeId))
        assertTrue("${saved.width}", saved.width in 600..1200)
        assertEquals(1.5, saved.height.toDouble() / saved.width, 0.01)
    }

    @Test
    fun `una foto girada se guarda derecha`() = runBlocking {
        val volumeId = addVolume()

        covers.chooseImage(volumeId, photo(width = 90, height = 60, rotated = true))

        val saved = BitmapFactory.decodeFile(coverOf(volumeId))
        assertEquals(60 to 90, saved.width to saved.height)
    }

    @Test
    fun `si la imagen no se abre todo sigue igual`() = runBlocking {
        val volumeId = addVolume { it.copy(coverPath = "/a.jpg", coverSource = CoverSource.FILE) }
        val text = File(folder.root, "nota.txt").apply { writeText("no es una imagen") }

        assertNull(covers.chooseImage(volumeId, Uri.fromFile(text).toString()))
        assertNull(covers.chooseImage(volumeId, "content://no/existe"))

        assertEquals("/a.jpg", coverOf(volumeId))
        assertNull(covers.options(volumeId)?.user)
    }

    @Test
    fun `deshacer devuelve la anterior y olvida la imagen descartada`() = runBlocking {
        val volumeId = addVolume()
        covers.chooseImage(volumeId, photo())
        val first = coverOf(volumeId)
        covers.choose(volumeId, "/a.jpg", CoverSource.FILE)

        val change = checkNotNull(covers.chooseImage(volumeId, photo()))
        val discarded = checkNotNull(coverOf(volumeId))
        covers.undo(change)

        assertEquals("/a.jpg", coverOf(volumeId))
        assertEquals(CoverSource.FILE, volume(volumeId).coverSource)
        assertFalse(File(discarded).exists())
        assertEquals(first, covers.options(volumeId)?.user)
    }

    @Test
    fun `deshacer no pisa una portada que cambio despues`() = runBlocking {
        val volumeId = addVolume { it.copy(coverPath = "/a.jpg") }
        val change = checkNotNull(covers.choose(volumeId, "/b.jpg", CoverSource.FILE))
        covers.choose(volumeId, "/c.jpg", CoverSource.FILE)

        covers.undo(change)

        assertEquals("/c.jpg", coverOf(volumeId))
    }

    @Test
    fun `al elegir otra imagen solo se guardan las dos ultimas de ese tomo`() = runBlocking {
        val volumeId = addVolume()
        val neighbour = addVolume()
        covers.chooseImage(neighbour, photo())
        val saved =
            List(3) {
                covers.chooseImage(volumeId, photo())
                checkNotNull(coverOf(volumeId))
            }

        assertEquals(listOf(false, true, true), saved.map { File(it).exists() })
        // Un nombre nuevo cada vez: si no, se seguiría viendo la anterior.
        assertNotEquals(saved[1], saved[2])
        assertTrue(File(checkNotNull(coverOf(neighbour))).exists())
    }

    private suspend fun addVolume(
        catalogEntryId: Long? = null,
        change: (VolumeEntity) -> VolumeEntity = { it }
    ): Long {
        val series = database.seriesDao()
        val seriesId = series.insert(seriesRow().copy(catalogEntryId = catalogEntryId))
        return series.insert(change(volumeRow(seriesId, 1.0)))
    }

    /** Devuelve la portada del archivo, o `null` si no trae. */
    private suspend fun addFile(volumeId: Long, language: String, cover: Boolean): String? {
        val fingerprint = "$volumeId-$language"
        database.bookFileDao().insert(
            fileRow("content://$fingerprint", volumeId)
                .copy(language = language, fingerprint = fingerprint)
        )
        return if (cover) files.save(bitmap(60, 90), fingerprint) else null
    }

    private suspend fun volume(volumeId: Long) = checkNotNull(database.seriesDao().volume(volumeId))

    private suspend fun coverOf(volumeId: Long) = volume(volumeId).coverPath

    /** Una foto del celular. [rotated] lleva la marca de que se tomó con el celular de lado. */
    private fun photo(width: Int = 60, height: Int = 90, rotated: Boolean = false): String {
        val jpeg =
            ByteArrayOutputStream()
                .also { bitmap(width, height).compress(Bitmap.CompressFormat.JPEG, 90, it) }
                .toByteArray()
        val file = File.createTempFile("foto", ".jpg", folder.root)
        file.writeBytes(if (rotated) jpeg.take(2).toByteArray() + ROTATED + jpeg.drop(2) else jpeg)
        return Uri.fromFile(file).toString()
    }

    private fun bitmap(width: Int, height: Int) =
        Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888).apply {
            eraseColor(Color.BLUE)
        }

    /** Cada vez que se le pregunta ha pasado un segundo. */
    private class TestClock : Clock {
        private var seconds = 0L

        override fun now(): Instant = Instant.fromEpochSeconds(++seconds)
    }

    private companion object {
        /** Datos Exif de un JPEG que solo dicen "girar 90 grados a la derecha". */
        val ROTATED: ByteArray =
            listOf(
                0xFF, 0xE1, 0x00, 0x22, 0x45, 0x78, 0x69, 0x66, 0x00, 0x00,
                0x4D, 0x4D, 0x00, 0x2A, 0x00, 0x00, 0x00, 0x08, 0x00, 0x01,
                0x01, 0x12, 0x00, 0x03, 0x00, 0x00, 0x00, 0x01, 0x00, 0x06,
                0x00, 0x00, 0x00, 0x00, 0x00, 0x00
            ).map { it.toByte() }.toByteArray()
    }
}
