package app.raccoontail.importing

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.series.IncompleteCoverRepository
import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.SeriesKind
import java.io.ByteArrayOutputStream
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

private const val THUMBNAIL = 240
private const val FULL = 500

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class FullCoversTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val files = CoverFiles(context)
    private val catalog = CatalogRepository(database, files, Clock.System)
    private val internet = FakeCovers(image(FULL, Bitmap.CompressFormat.JPEG))
    private val covers =
        FullCovers(
            IncompleteCoverRepository(database, files, catalog),
            BookDetailsReader(BookOpener(context)),
            CoverDownloads(internet.client, catalog)
        )

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `la del archivo se completa cuando aparece`() = runBlocking {
        val volumeId = addVolume(CoverSource.FILE)
        val fileId = addFile(volumeId, FilePresence.MISSING)

        covers.load()
        assertEquals(THUMBNAIL, coverWidth(volumeId))

        val row = checkNotNull(database.bookFileDao().byId(fileId))
        database.bookFileDao().update(row.copy(presence = FilePresence.PRESENT))
        covers.load()
        assertEquals(FULL, coverWidth(volumeId))
    }

    @Test
    fun `la del catalogo se descarga una sola vez`() = runBlocking {
        val first = addVolume(CoverSource.CATALOG)
        covers.load()
        assertEquals(FULL, coverWidth(first))

        // Otro respaldo trae un tomo más de la misma obra.
        val second = addVolume(CoverSource.CATALOG)
        covers.load()

        assertEquals(FULL, coverWidth(second))
        assertEquals(1, internet.downloads)
    }

    @Test
    fun `la que no cabia en el respaldo tambien vuelve`() = runBlocking {
        val fromFile = addVolume(CoverSource.FILE)
        val fromCatalog = addVolume(CoverSource.CATALOG)
        database.seriesDao().updateCover(fromFile, path = null, CoverSource.FILE)
        database.seriesDao().updateCover(fromCatalog, path = null, CoverSource.CATALOG)

        covers.load()
        // Son de la misma obra, pero esta espera la de su archivo.
        assertNull(database.seriesDao().volume(fromFile)?.coverPath)
        assertEquals(FULL, coverWidth(fromCatalog))

        addFile(fromFile, FilePresence.PRESENT)
        covers.load()
        assertEquals(FULL, coverWidth(fromFile))
    }

    private suspend fun addVolume(source: CoverSource): Long {
        val work = catalog.save(listOf(MAKEINE)).single()
        val dao = database.seriesDao()
        val seriesId =
            dao.insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Makeine",
                    catalogEntryId = work.id,
                    createdAt = Instant.fromEpochSeconds(1)
                )
            )
        val id =
            dao.insert(
                VolumeEntity(
                    seriesId = seriesId,
                    number = 1.0,
                    createdAt = Instant.fromEpochSeconds(1)
                )
            )
        val thumbnail = temporary.newFile()
        thumbnail.writeBytes(image(THUMBNAIL, Bitmap.CompressFormat.JPEG))
        File(context.filesDir, "covers").mkdirs()
        val path = files.saveFromBackup(thumbnail, id, chosenAt = null)
        dao.updateCover(id, path, source)
        return id
    }

    private suspend fun addFile(volumeId: Long, presence: FilePresence): Long {
        val epub = File(temporary.root, "libro.epub")
        writeTestEpub(epub, cover = image(FULL, Bitmap.CompressFormat.PNG))
        return database.bookFileDao().insert(
            BookFileEntity(
                volumeId = volumeId,
                documentUri = Uri.fromFile(epub).toString(),
                relativePath = "libro.epub",
                fileName = "libro.epub",
                format = BookFormat.EPUB,
                sizeBytes = 1,
                lastModifiedAt = Instant.fromEpochSeconds(1),
                fingerprint = "huella",
                presence = presence,
                addedAt = Instant.fromEpochSeconds(1)
            )
        )
    }

    private suspend fun coverWidth(volumeId: Long) =
        BitmapFactory.decodeFile(database.seriesDao().volume(volumeId)?.coverPath).width

    private fun image(width: Int, format: Bitmap.CompressFormat) = ByteArrayOutputStream()
        .also {
            Bitmap
                .createBitmap(width, width * 3 / 2, Bitmap.Config.ARGB_8888)
                .compress(format, 90, it)
        }.toByteArray()
}
