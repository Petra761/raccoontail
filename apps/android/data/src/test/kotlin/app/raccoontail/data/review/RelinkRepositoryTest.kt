package app.raccoontail.data.review

import android.net.Uri
import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.book.volumeDetails
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.ReadingStatus
import java.io.File
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RelinkRepositoryTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val files = database.bookFileDao()
    private val series = database.seriesDao()
    private val progress = database.readingProgressDao()
    private val relinks = testRelinks(context, database)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `el mismo archivo se enlaza donde se quedo`() = runBlocking {
        val uri = book("a.epub")
        val volumeId = addVolume(1.0)
        val missing = addMissing(volumeId, fingerprintOf(uri))

        assertEquals(RelinkResult.Linked, relinks.relink(volumeId, uri))

        val file = checkNotNull(files.byId(missing))
        assertEquals(uri to FilePresence.PRESENT, file.documentUri to file.presence)
        assertEquals(0.6, progress.byFile(missing)?.progression)
    }

    @Test
    fun `otro archivo no se usa sin preguntar`() = runBlocking {
        val volumeId = addVolume(1.0)
        addMissing(volumeId, "otra huella")
        val uri = book("nuevo.epub")

        val result = relinks.relink(volumeId, uri)

        assertEquals(RelinkResult.OtherFile(uri, "nuevo.epub", 0.6, bookmarkCount = 1), result)
        assertNull(files.byUri(uri))
    }

    @Test
    fun `al usar otro archivo se sigue en el mismo porcentaje`() = runBlocking {
        val volumeId = addVolume(1.0)
        val missing = addMissing(volumeId, "otra huella")
        val uri = book("nuevo.epub", language = "en")

        assertTrue(relinks.useOtherFile(volumeId, uri))

        val new = checkNotNull(files.byUri(uri))
        assertEquals(volumeId to "en", new.volumeId to new.language)
        assertEquals(fingerprintOf(uri), new.fingerprint)
        val moved = checkNotNull(progress.byFile(new.id))
        assertEquals(0.6, moved.progression, 0.0)
        assertEquals("cap2.xhtml", moved.locatorJson.toLocator()?.href.toString())
        val volume = checkNotNull(series.volume(volumeId))
        assertEquals(new.id, volume.lastReadFileId)
        assertEquals(ReadingStatus.READING, volume.readingStatus)
        // El que falta sigue en el tomo, por si vuelve.
        assertEquals(volumeId, files.byId(missing)?.volumeId)
        assertEquals(1, database.bookmarkDao().byFile(missing).size)
        val shown = SeriesRepository(database).shelf.first().single().volumes.single()
        assertEquals(listOf(uri), shown.availableFiles.map { it.uri })
    }

    @Test
    fun `se puede usar uno que estaba ignorado`() = runBlocking {
        val volumeId = addVolume(1.0)
        addMissing(volumeId, "otra huella")
        val uri = book("nuevo.epub")
        val ignored =
            files.insert(
                fileRow(uri).copy(
                    fingerprint = fingerprintOf(uri),
                    ignoredReason = IgnoreReason.REPLACED,
                    ignoredAt = Instant.fromEpochSeconds(1)
                )
            )

        assertTrue(relinks.relink(volumeId, uri) is RelinkResult.OtherFile)
        assertTrue(relinks.useOtherFile(volumeId, uri))

        val file = checkNotNull(files.byId(ignored))
        assertEquals(volumeId, file.volumeId)
        assertNull(file.ignoredReason)
    }

    @Test
    fun `el archivo de otro tomo no se quita de alli`() = runBlocking {
        val volumeId = addVolume(1.0)
        addMissing(volumeId, "otra huella")
        val uri = book("dos.epub")
        val other = series.insert(volumeRow(checkNotNull(series.volume(volumeId)).seriesId, 2.0))
        files.insert(fileRow(uri, other).copy(fingerprint = fingerprintOf(uri)))

        assertEquals(
            RelinkResult.OfOtherVolume("Make Heroine ga Oosugiru!", 2.0),
            relinks.relink(volumeId, uri)
        )
    }

    @Test
    fun `lo que no es un libro no cambia nada`() = runBlocking {
        val volumeId = addVolume(1.0)
        addMissing(volumeId, "otra huella")
        val photo = temporary.newFile("foto.jpg").apply { writeText("no soy un libro") }
        val uri = Uri.fromFile(photo).toString()

        assertEquals(RelinkResult.NotABook, relinks.relink(volumeId, uri))
        assertEquals(RelinkResult.NotABook, relinks.relink(volumeId, "$uri-no-existe"))
        assertFalse(relinks.useOtherFile(volumeId, uri))

        assertEquals(1, files.ofVolume(volumeId).size)
    }

    private fun book(name: String, language: String = "es"): String {
        val file = File(temporary.root, name)
        writeTestEpub(file, volumeDetails("Tomo", "Makeine", "1", language))
        return Uri.fromFile(file).toString()
    }

    private suspend fun fingerprintOf(uri: String) =
        checkNotNull(FileFingerprinter(context).fingerprint(uri))

    private suspend fun addVolume(number: Double) =
        series.insert(volumeRow(series.insert(seriesRow()), number, ReadingStatus.READING))

    /** Un archivo recuperado de un respaldo, leído hasta el 60 % y con un marcador. */
    private suspend fun addMissing(volumeId: Long, fingerprint: String): Long {
        val id =
            files.insert(
                fileRow("backup:$fingerprint", volumeId).copy(
                    fingerprint = fingerprint,
                    presence = FilePresence.MISSING
                )
            )
        progress.save(ReadingProgressEntity(id, "{}", null, 0.6, 0, Instant.fromEpochSeconds(5)))
        database.bookmarkDao().insert(
            BookmarkEntity(
                fileId = id,
                locatorJson = "{}",
                createdAt = Instant.fromEpochSeconds(1)
            )
        )
        series.updateLastReadFile(volumeId, id)
        return id
    }
}
