package app.raccoontail.data.backup

import android.graphics.Bitmap
import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.Library
import app.raccoontail.domain.backup.LibraryCover
import app.raccoontail.domain.backup.LibraryFile
import app.raccoontail.domain.backup.LibraryProgress
import app.raccoontail.domain.backup.LibrarySeries
import app.raccoontail.domain.backup.LibraryVolume
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import java.util.zip.ZipEntry
import java.util.zip.ZipFile
import java.util.zip.ZipOutputStream
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.JsonObject
import org.junit.Assert.assertEquals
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
class BackupArchiveTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val archive = BackupArchive(context)
    private val someDay = Instant.fromEpochSeconds(1_000)

    @Test
    fun `se lee lo que se escribio`() {
        val backup = Backup(createdAt = someDay, library = Library())

        assertEquals(BackupReadResult.Read(backup), read(write(backup)))
    }

    @Test
    fun `una foto o un zip cualquiera no son un respaldo`() {
        assertEquals(BackupReadResult.NotABackup, read("hola".toByteArray()))
        assertEquals(BackupReadResult.NotABackup, read(zip("nota.txt" to "hola")))
        assertEquals(BackupReadResult.NotABackup, read(zip("respaldo.json" to "hola")))
        assertEquals(BackupReadResult.NotABackup, read(zip("respaldo.json" to "{}")))
        assertEquals(BackupReadResult.NotABackup, read(zip("respaldo.json" to """{"format":1}""")))
    }

    @Test
    fun `un respaldo cortado a la mitad no se usa`() {
        val whole = write(Backup(createdAt = someDay, library = libraryWithCovers()))

        assertEquals(BackupReadResult.NotABackup, read(whole.copyOf(whole.size / 2)))
    }

    @Test
    fun `uno de un formato mas nuevo pide actualizar la app`() {
        val newer = zip("respaldo.json" to """{"format":2,"biblioteca":"otra cosa"}""")

        assertEquals(BackupReadResult.TooNew, read(newer))
    }

    @Test
    fun `lo que la app no conoce se ignora`() {
        val text = """{"format":1,"createdAt":"2026-12-20T21:15:00Z","library":{},"extra":true}"""

        assertTrue(read(zip("respaldo.json" to text)) is BackupReadResult.Read)
    }

    @Test
    fun `una imagen no puede salir de su carpeta`() {
        val library =
            Library(listOf(series(LibraryCover("../../fuera.jpg", CoverSource.USER, someDay))))
        val text = archive.textOf(Backup(createdAt = someDay, library = library))

        val result = read(zip("respaldo.json" to text, "portadas/../../fuera.jpg" to "x"))

        assertNull(onlyCover(result)?.path)
        assertTrue(context.cacheDir.walk().none { it.name == "fuera.jpg" })
    }

    @Test
    fun `lo que no es una imagen se deja fuera`() {
        val library = Library(listOf(series(LibraryCover("1.jpg", CoverSource.USER, someDay))))
        val text = archive.textOf(Backup(createdAt = someDay, library = library))

        val result = read(zip("respaldo.json" to text, "portadas/1.jpg" to "no soy una imagen"))

        // La que eligió el usuario ya no está: el tomo vuelve a la de su archivo.
        assertEquals(LibraryCover("1.jpg", CoverSource.FILE), onlyCover(result))
    }

    @Test
    fun `si no caben todas las portadas van primero las elegidas`() {
        val backup = Backup(createdAt = someDay, library = libraryWithCovers())
        val chosenBytes = File(checkNotNull(backup.library.volumes.last().cover?.path)).length()

        assertEquals(listOf(1.0, 2.0), numbersWithCover(write(backup)))
        assertEquals(listOf(2.0), numbersWithCover(write(backup, maxImageBytes = chosenBytes)))
        assertEquals(emptyList<Double>(), numbersWithCover(write(backup, maxImageBytes = 10)))
    }

    @Test
    fun `de las demas van las de lo ultimo que se leyo`() {
        val volumes =
            series(
                LibraryCover("1.jpg", CoverSource.FILE, path = image()),
                LibraryCover("2.jpg", CoverSource.FILE, path = image()),
                LibraryCover("3.jpg", CoverSource.CATALOG, path = image())
            ).volumes.mapIndexed { index, volume ->
                // El 2 no se ha leído, y el 3 es lo último.
                if (index == 1) volume else volume.copy(files = listOf(fileReadAt(index.toLong())))
            }
        val library = Library(listOf(series().copy(volumes = volumes)))
        val backup = Backup(createdAt = someDay, library = library)
        val oneImage = imageSizes(write(backup)).max()

        assertEquals(listOf(3.0), numbersWithCover(write(backup, maxImageBytes = oneImage)))
        assertEquals(
            listOf(1.0, 3.0),
            numbersWithCover(write(backup, maxImageBytes = oneImage * 2))
        )
        val covers = (read(write(backup, 0)) as BackupReadResult.Read).backup.library.volumes
        assertEquals(
            listOf(CoverSource.FILE, CoverSource.FILE, CoverSource.CATALOG),
            covers.map { it.cover?.source }
        )
    }

    @Test
    fun `un archivo que no se abre se distingue de uno que no es respaldo`() = runBlocking {
        assertEquals(BackupReadResult.Unreadable, archive.read { throw IOException() })
        assertEquals(BackupReadResult.Unreadable, archive.read { null })
    }

    private fun numbersWithCover(bytes: ByteArray) =
        (read(bytes) as BackupReadResult.Read).backup.library.volumes
            .filter { it.cover?.path != null }
            .map { it.number }

    private fun onlyCover(result: BackupReadResult) =
        (result as BackupReadResult.Read).backup.library.volumes
            .single()
            .cover

    private fun imageSizes(zip: ByteArray): List<Long> {
        val file = folder.newFile().apply { writeBytes(zip) }
        return ZipFile(file).use { opened ->
            opened.entries().toList().filter { it.name.endsWith(".jpg") }.map { it.size }
        }
    }

    private fun fileReadAt(seconds: Long) = LibraryFile(
        fingerprint = "huella-$seconds",
        name = "libro.epub",
        format = BookFormat.EPUB,
        sizeBytes = 1,
        addedAt = someDay,
        progress =
            LibraryProgress(
                position = JsonObject(emptyMap()),
                progression = 0.5,
                updatedAt = Instant.fromEpochSeconds(seconds)
            )
    )

    private fun libraryWithCovers() = Library(
        listOf(
            series(
                LibraryCover("1.jpg", CoverSource.FILE, path = image()),
                LibraryCover("2.jpg", CoverSource.USER, someDay, path = image())
            )
        )
    )

    private fun series(vararg covers: LibraryCover) = LibrarySeries(
        kind = SeriesKind.LIGHT_NOVEL,
        title = "Overlord",
        addedAt = someDay,
        volumes =
            covers.mapIndexed { index, cover ->
                LibraryVolume(number = index + 1.0, addedAt = someDay, cover = cover)
            }
    )

    private fun image(): String {
        val file = folder.newFile()
        file.outputStream().use {
            Bitmap
                .createBitmap(600, 900, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.JPEG, 90, it)
        }
        return file.path
    }

    private fun write(backup: Backup, maxImageBytes: Long? = null): ByteArray = runBlocking {
        ByteArrayOutputStream().also { archive.write(backup, it, maxImageBytes) }.toByteArray()
    }

    private fun read(bytes: ByteArray) = runBlocking { archive.read { bytes.inputStream() } }

    private fun zip(vararg entries: Pair<String, String>): ByteArray {
        val bytes = ByteArrayOutputStream()
        ZipOutputStream(bytes).use { zip ->
            for ((name, text) in entries) {
                zip.putNextEntry(ZipEntry(name))
                zip.write(text.toByteArray())
            }
        }
        return bytes.toByteArray()
    }
}
