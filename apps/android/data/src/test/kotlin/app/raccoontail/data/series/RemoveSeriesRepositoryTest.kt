package app.raccoontail.data.series

import android.database.SQLException
import android.graphics.Bitmap
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.progressRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.review.ApprovalRepository
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.review.SameProgress
import app.raccoontail.data.review.TestReview
import app.raccoontail.data.review.approvable
import app.raccoontail.data.review.volume
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.ShelfSeries
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RemoveSeriesRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val covers = CoverFiles(context)
    private val review = ReviewRepository(database, Clock.System)
    private val approvals =
        ApprovalRepository(database, SameProgress(BookOpener(context)), Clock.System)
    private val shelf = SeriesRepository(database).shelf
    private val test = TestReview(database, context)
    private val removals = RemoveSeriesRepository(database, covers, Clock.System)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `borra lo de la serie y no toca las demas`() = runBlocking {
        val removed = addRead("Overlord")
        val kept = addRead("Spice and Wolf")

        assertTrue(removals.remove(series("Overlord").id))

        assertEquals(listOf("Spice and Wolf"), shelf.first().map { it.title })
        assertNull(database.readingProgressDao().byFile(removed))
        assertTrue(database.bookmarkDao().byFile(removed).isEmpty())
        assertNotNull(database.readingProgressDao().byFile(kept))
        assertEquals(1, database.bookmarkDao().byFile(kept).size)
    }

    @Test
    fun `los archivos quedan ignorados con su motivo`() = runBlocking {
        val fileId = addRead("Overlord")

        removals.remove(series("Overlord").id)

        val ignored = review.ignored.first().single()
        assertEquals(fileId to IgnoreReason.REMOVED_FROM_LIBRARY, ignored.fileId to ignored.reason)
        assertTrue(review.pending.first().isEmpty())
    }

    @Test
    fun `tambien lo de un archivo que ya no se encuentra`() = runBlocking {
        val fileId = addRead("Overlord")
        test.files.markMissing(test.folderId, foundUris = emptySet())

        removals.remove(series("Overlord").id)

        assertNull(database.readingProgressDao().byFile(fileId))
        // Si vuelve a aparecer, sigue quitado.
        test.find("Overlord.epub")
        assertEquals(fileId, review.ignored.first().single().fileId)
    }

    @Test
    fun `al recuperar un archivo vuelve a la revision sin nada de antes`() = runBlocking {
        val fileId = addRead("Overlord")
        removals.remove(series("Overlord").id)

        review.restore(fileId)

        assertEquals(fileId, review.pending.first().single().fileId)
        assertTrue(review.ignored.first().isEmpty())
        approvals.approve(review.approvable())
        val volume = series("Overlord").volumes.single()
        assertNull(volume.progression)
        assertEquals(0, volume.files.single().bookmarkCount)
    }

    @Test
    fun `recuperar un archivo del que no hay ficha de revision lo importa de nuevo`() =
        runBlocking {
            val fileId = addRead("Overlord")
            database.reviewDao().delete(fileId)
            removals.remove(series("Overlord").id)

            review.restore(fileId)

            assertTrue(review.ignored.first().isEmpty())
            assertEquals(fileId, test.imports.filesToImport().single().id)
        }

    @Test
    fun `si algo falla a mitad no se borra nada`() = runBlocking {
        val fileId = addRead("Overlord")
        val image = userCover(series("Overlord").volumes.single().id)
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fallo BEFORE DELETE ON series BEGIN SELECT RAISE(ABORT, 'fallo'); END"
        )

        assertThrows(SQLException::class.java) {
            runBlocking { removals.remove(series("Overlord").id) }
        }

        assertEquals(fileId, series("Overlord").volumes.single().files.single().fileId)
        assertNotNull(database.readingProgressDao().byFile(fileId))
        assertEquals(1, database.bookmarkDao().byFile(fileId).size)
        assertTrue(review.ignored.first().isEmpty())
        assertTrue(image.exists())
    }

    @Test
    fun `se borran las portadas que eligio el usuario`() = runBlocking {
        addRead("Overlord")
        val image = userCover(series("Overlord").volumes.single().id)

        removals.remove(series("Overlord").id)

        assertFalse(image.exists())
    }

    @Test
    fun `quitar una serie que ya no esta no hace nada`() = runBlocking {
        addRead("Overlord")

        assertFalse(removals.remove(99))

        assertEquals(1, shelf.first().size)
    }

    /** Un libro del estante a medio leer, con un marcador. Devuelve su archivo. */
    private suspend fun addRead(title: String): Long {
        val fileId = test.import("$title.epub", volume(title, 1.0))
        approvals.approve(review.approvable())
        database.readingProgressDao().save(progressRow(fileId, Instant.fromEpochSeconds(5)))
        database.bookmarkDao().insert(
            BookmarkEntity(
                fileId = fileId,
                locatorJson = "{}",
                createdAt = Instant.fromEpochSeconds(1)
            )
        )
        return fileId
    }

    private suspend fun userCover(volumeId: Long): File {
        val bitmap = Bitmap.createBitmap(2, 3, Bitmap.Config.ARGB_8888)
        val path = covers.save(bitmap, "user_${volumeId}_1")
        database.seriesDao().updateCover(volumeId, path, CoverSource.USER)
        return File(path)
    }

    private suspend fun series(title: String): ShelfSeries =
        shelf.first().single { it.title == title }
}
