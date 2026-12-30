package app.raccoontail.data.review

import android.net.Uri
import app.raccoontail.data.book.BookDetails
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import java.io.File
import kotlin.time.Clock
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
class ApprovalRepositoryTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val review = ReviewRepository(database, Clock.System)
    private val approvals =
        ApprovalRepository(
            database,
            SameProgress(BookOpener(RuntimeEnvironment.getApplication())),
            Clock.System
        )
    private val seriesRepository = SeriesRepository(database)
    private val test = TestReview(database, RuntimeEnvironment.getApplication())

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `aprobar crea la serie con sus tomos en orden`() = runBlocking {
        test.import("c.epub", volume("Overlord", 10.0))
        test.import("a.epub", volume("Overlord", 2.0))
        test.import("b.epub", volume("Overlord", 1.5))

        approveReady()

        val series = shelf().single()
        assertEquals("Overlord", series.title)
        assertEquals(listOf(1.5, 2.0, 10.0), series.volumes.map { it.number })
        assertEquals("a.epub", series.volumes[1].files.single().fileName)
        assertTrue(review.entries.first().isEmpty())
    }

    @Test
    fun `un tomo nuevo se une a la serie por otro de sus titulos`() = runBlocking {
        test.import("a.epub", volume("Losing Heroines!", 1.0, title = "Make Heroine - Volumen 01"))
        approveReady()

        test.import("Make Heroine 02.epub")
        approveReady()

        assertEquals(listOf(1.0, 2.0), shelf().single().volumes.map { it.number })
    }

    @Test
    fun `dos archivos del mismo tomo no crean dos tomos`() = runBlocking {
        val spanish = test.import("a.epub", volume("Overlord", 1.0, language = "es"))
        val english = test.import("b.epub", volume("Overlord", 1.0, language = "en"))

        // Aunque se pidan los dos a la vez, el segundo espera la decisión del usuario.
        approvals.approve(listOf(spanish, english))

        val waiting = review.entries.first().single() as ReviewEntry.SameVolume
        assertEquals(english, waiting.book.fileId)

        approvals.addToVolume(english, waiting.volume.id)

        val volume = shelf().single().volumes.single()
        assertEquals(setOf("a.epub", "b.epub"), volume.files.map { it.fileName }.toSet())
    }

    @Test
    fun `un libro suelto es una serie con un tomo sin numero`() = runBlocking {
        test.import("x.epub", BookDetails(title = "El Principito", author = "Saint-Exupéry"))

        approveReady()

        assertNull(shelf().single().volumes.single().number)
        assertTrue(shelf().single().isStandalone)
        assertEquals(listOf("Saint-Exupéry"), database.seriesDao().authors(shelf().single().id))
    }

    @Test
    fun `un libro empezado entra como leyendo y uno solo ojeado no`() = runBlocking {
        saveProgress(test.import("a.epub", volume("Overlord", 1.0)), progression = 0.4)
        saveProgress(test.import("b.epub", volume("Overlord", 2.0)), progression = 0.001)

        approveReady()

        assertEquals(
            listOf(ReadingStatus.READING, ReadingStatus.PENDING),
            shelf().single().volumes.map { it.status }
        )
        assertEquals(0.4, shelf().single().volumes.first().files.single().progression)
    }

    @Test
    fun `deshacer devuelve los libros a la revision y quita la serie`() = runBlocking {
        test.import("a.epub", volume("Overlord", 1.0))
        test.import("b.epub", volume("Overlord", 2.0))
        val before = review.entries.first()

        approvals.undo(approveReady())

        assertEquals(before, review.entries.first())
        assertEquals(emptyList<ShelfSeries>(), shelf())
    }

    @Test
    fun `deshacer no se lleva los libros que entraron despues`() = runBlocking {
        test.import("a.epub", volume("Overlord", 1.0))
        val first = approveReady()
        test.import("b.epub", volume("Overlord", 2.0))
        approveReady()

        approvals.undo(first)

        assertEquals(listOf(2.0), shelf().single().volumes.map { it.number })
        assertEquals("a.epub", review.pending.first().single().fileName)
    }

    @Test
    fun `deshacer un archivo agregado deja el tomo como estaba`() = runBlocking {
        val spanish = test.import("a.epub", volume("Overlord", 1.0))
        approveReady()
        val before = shelf()
        val english = test.import("b.epub", volume("Overlord", 1.0, language = "en"))
        saveProgress(english, progression = 0.5)
        val volumeId = before.single().volumes.single().id

        approvals.undo(approvals.addToVolume(english, volumeId))

        assertEquals(before, shelf())
        val volume = checkNotNull(database.seriesDao().volume(volumeId))
        assertEquals(ReadingStatus.PENDING, volume.readingStatus)
        assertNull(volume.lastReadFileId)
        assertEquals(spanish, shelf().single().volumes.single().files.single().fileId)
    }

    @Test
    fun `deshacer un archivo agregado conserva la portada elegida mientras tanto`() = runBlocking {
        test.import("a.epub", volume("Overlord", 1.0))
        approveReady()
        val volumeId = shelf().single().volumes.single().id
        val english = test.import("b.epub", volume("Overlord", 1.0, language = "en"))
        val approval = approvals.addToVolume(english, volumeId)

        database.seriesDao().updateCover(volumeId, "/mia.jpg", CoverSource.USER)
        approvals.undo(approval)

        val volume = checkNotNull(database.seriesDao().volume(volumeId))
        assertEquals("/mia.jpg", volume.coverPath)
        assertEquals(CoverSource.USER, volume.coverSource)
    }

    @Test
    fun `corregir un libro lo cambia de grupo y ya no hay que comprobarlo`() = runBlocking {
        val id = test.import("x91k.epub")
        test.import("a.epub", volume("Overlord", 1.0))
        assertEquals(1, review.approvable().size)

        review.correct(id, BookCorrection("overlord", SeriesKind.LIGHT_NOVEL, "Maruyama"), 2.0)

        val group = review.entries.first().single() as ReviewEntry.SeriesGroup
        assertEquals(listOf(1.0, 2.0), group.approvable.map { it.volumeNumber })
        assertEquals("Maruyama", group.books[1].author)
    }

    @Test
    fun `corregir un grupo conserva el tomo de cada archivo`() = runBlocking {
        val ids = listOf(test.import("Makeine/01.epub"), test.import("Makeine/02.epub"))
        val doubtful = test.import("Makeine/x 04.epub", BookDetails(title = "Makeine Vol 3"))

        review.correctAll(
            ids + doubtful,
            BookCorrection("Make Heroine", SeriesKind.LIGHT_NOVEL, null)
        )

        val group = review.entries.first().single() as ReviewEntry.SeriesGroup
        assertEquals("Make Heroine", group.title)
        // Con el título confirmado solo sigue en duda el que tiene dos tomos distintos.
        assertEquals(listOf(1.0, 2.0), group.approvable.map { it.volumeNumber })
        assertEquals(3, group.books.size)
    }

    @Test
    fun `el titulo que traia el archivo sirve para los siguientes tomos`() = runBlocking {
        val id = test.import("a.epub", volume("Losing Heroines!", 1.0))
        review.correct(id, BookCorrection("Makeine", SeriesKind.LIGHT_NOVEL, null), 1.0)
        approveReady()

        test.import("b.epub", volume("Losing Heroines!", 2.0))

        assertEquals("Makeine", (review.entries.first().single() as ReviewEntry.SeriesGroup).title)
    }

    @Test
    fun `reemplazar lleva el progreso al archivo nuevo e ignora el anterior`() = runBlocking {
        val old = test.import("a.epub", volume("Overlord", 1.0))
        saveProgress(old, progression = 0.6)
        database.bookmarkDao().insert(bookmark(old))
        approveReady()
        val new = importRealBook("nuevo.epub", volume("Overlord", 1.0))
        val entry = review.entries.first().single() as ReviewEntry.SameVolume

        assertTrue(approvals.replace(new, entry.current.fileId, entry.volume.id))

        val volume = shelf().single().volumes.single()
        assertEquals(new, volume.files.single().fileId)
        val progress = checkNotNull(database.readingProgressDao().byFile(new))
        assertEquals(0.6, progress.progression, 0.0)
        assertEquals("cap2.xhtml", progress.locatorJson.toLocator()?.href.toString())
        assertEquals(new, database.seriesDao().volume(entry.volume.id)?.lastReadFileId)
        assertEquals(
            ReadingStatus.READING,
            database.seriesDao().volume(entry.volume.id)?.readingStatus
        )

        val ignored = review.ignored.first().single()
        assertEquals(old to IgnoreReason.REPLACED, ignored.fileId to ignored.reason)
        assertEquals(1, database.bookmarkDao().byFile(old).size)
    }

    @Test
    fun `si el archivo nuevo no se abre no se reemplaza nada`() = runBlocking {
        val old = test.import("a.epub", volume("Overlord", 1.0))
        saveProgress(old, progression = 0.6)
        approveReady()
        val before = shelf()
        val new = importRealBook("nuevo.epub", volume("Overlord", 1.0))
        assertTrue(File(temporary.root, "nuevo.epub").delete())

        assertFalse(approvals.replace(new, old, before.single().volumes.single().id))

        assertEquals(before, shelf())
        assertEquals(new, review.pending.first().single().fileId)
    }

    @Test
    fun `un archivo nuevo del tomo que falta sigue donde iba y el otro se queda`() = runBlocking {
        val missing = test.import("a.epub", volume("Overlord", 1.0))
        saveProgress(missing, progression = 0.6)
        database.bookmarkDao().insert(bookmark(missing))
        approveReady()
        test.files.markMissing(test.folderId, foundUris = emptySet())
        val new = importRealBook("nuevo.epub", volume("Overlord", 1.0))
        val entry = review.entries.first().single() as ReviewEntry.SameVolume
        assertTrue(entry.isMissing)
        val before = shelf()

        val approval = checkNotNull(approvals.useForMissing(new, entry.volume.id))

        val volume = shelf().single().volumes.single()
        assertEquals(setOf(missing, new), volume.files.map { it.fileId }.toSet())
        assertEquals(new, volume.lastReadFileId)
        assertEquals(0.6, database.readingProgressDao().byFile(new)?.progression)
        assertEquals(1, database.bookmarkDao().byFile(missing).size)

        approvals.undo(approval)
        assertEquals(before, shelf())
        assertNull(database.readingProgressDao().byFile(new))
        assertEquals(new, review.pending.first().single().fileId)
    }

    @Test
    fun `un libro que ya salio de la revision no reemplaza a otro`() = runBlocking {
        val old = test.import("a.epub", volume("Overlord", 1.0))
        approveReady()
        val before = shelf()
        val new = test.import("b.epub", volume("Overlord", 1.0))
        review.ignore(new)

        assertFalse(approvals.replace(new, old, before.single().volumes.single().id))

        assertEquals(before, shelf())
    }

    @Test
    fun `recuperar un archivo ignorado lo devuelve a la revision`() = runBlocking {
        val id = test.import("a.epub", volume("Overlord", 1.0))
        review.ignore(id)
        assertTrue(review.entries.first().isEmpty())
        assertEquals(id, review.ignored.first().single().fileId)

        review.restore(id)

        assertEquals(id, review.pending.first().single().fileId)
        assertTrue(review.ignored.first().isEmpty())
    }

    @Test
    fun `si se borra el original el tomo pasa a la copia ignorada`() = runBlocking {
        test.import("a.epub", volume("Overlord", 1.0), fingerprint = "igual")
        approveReady()
        val copy = test.import("copia.epub", volume("Overlord", 1.0), fingerprint = "igual")
        review.ignore(copy)

        test.files.markMissing(test.folderId, foundUris = setOf(test.uri("copia.epub")))
        test.files.joinTwins()

        val file = shelf().single().volumes.single().files.single()
        assertEquals("copia.epub" to false, file.fileName to file.isMissing)
        assertTrue(review.ignored.first().isEmpty())
    }

    @Test
    fun `un archivo suelto se une al que esta en revision y no a su copia ignorada`() =
        runBlocking {
            val copy = test.import("copia.epub", volume("Overlord", 1.0), fingerprint = "igual")
            review.ignore(copy)
            val original = test.import("a.epub", volume("Overlord", 1.0), fingerprint = "igual")
            database.bookFileDao().insert(
                fileRow("content://descargas/1").copy(fingerprint = "igual")
            )

            test.files.joinTwins()

            assertEquals(original, database.bookFileDao().byUri("content://descargas/1")?.id)
        }

    private suspend fun approveReady(): Approval = approvals.approve(review.approvable())

    private suspend fun shelf() = seriesRepository.shelf.first()

    private suspend fun saveProgress(fileId: Long, progression: Double) =
        database.readingProgressDao().save(
            ReadingProgressEntity(fileId, "{}", null, progression, 0, Instant.fromEpochSeconds(5))
        )

    /** Un archivo que existe de verdad, para poder abrirlo. */
    private suspend fun importRealBook(name: String, details: BookDetails): Long {
        val file = File(temporary.root, name).also(::writeTestEpub)
        val id = test.import(name, details)
        val row = checkNotNull(database.bookFileDao().byUri(test.uri(name)))
        database.bookFileDao().update(row.copy(documentUri = Uri.fromFile(file).toString()))
        return id
    }

    private fun bookmark(fileId: Long) = BookmarkEntity(
        fileId = fileId,
        locatorJson = "{}",
        createdAt = Instant.fromEpochSeconds(1)
    )
}
