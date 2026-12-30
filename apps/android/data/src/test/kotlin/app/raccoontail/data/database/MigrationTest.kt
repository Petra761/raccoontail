package app.raccoontail.data.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
import app.raccoontail.domain.ReadingStatus
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val DATABASE_NAME = "migracion.db"

@RunWith(RobolectricTestRunner::class)
class MigrationTest {
    @get:Rule
    val helper =
        MigrationTestHelper(
            InstrumentationRegistry.getInstrumentation(),
            RaccoonTailDatabase::class.java
        )

    @Test
    fun `actualizar la base de datos conserva los archivos y su progreso`() = runBlocking {
        helper.createDatabase(DATABASE_NAME, 1).use { old ->
            old.execSQL(
                "INSERT INTO book_file (id, document_uri, relative_path, file_name, format, " +
                    "size_bytes, last_modified_at, added_at) " +
                    "VALUES (3, 'content://libro', 'libro.epub', 'libro.epub', 'EPUB', 10, 1, 1)"
            )
            old.execSQL(
                "INSERT INTO reading_progress (file_id, locator_json, progression, updated_at) " +
                    "VALUES (3, '{}', 0.4, 5)"
            )
        }

        val database = openCurrentDatabase()

        val file = checkNotNull(database.bookFileDao().byUri("content://libro"))
        assertEquals(3L, file.id)
        assertEquals(emptyList<String>(), database.previousAddressDao().ofFile(file.id))
        assertEquals(0.4, database.readingProgressDao().byFile(3)?.progression)
        database.close()
    }

    @Test
    fun `actualizar conserva la lista de revision`() = runBlocking {
        helper.createDatabase(DATABASE_NAME, 2).use { old ->
            old.execSQL(
                "INSERT INTO book_file (id, document_uri, relative_path, file_name, format, " +
                    "size_bytes, last_modified_at, added_at) " +
                    "VALUES (3, 'content://libro', 'libro.epub', 'libro.epub', 'EPUB', 10, 1, 1)"
            )
            old.execSQL(
                "INSERT INTO review_item (file_id, status, proposal_source, proposed_title, " +
                    "created_at, updated_at) VALUES (3, 'READY', 'FILE_ONLY', 'Overlord', 1, 1)"
            )
        }

        val database = openCurrentDatabase()

        val item = checkNotNull(database.reviewDao().byFile(3))
        assertEquals("Overlord", item.proposedTitle)
        assertEquals(false, item.needsCheck)
        assertEquals(null, item.proposedAuthor)
        database.close()
    }

    @Test
    fun `actualizar deja los libros en revision esperando la consulta`() = runBlocking {
        helper.createDatabase(DATABASE_NAME, 3).use { old ->
            for ((id, status) in listOf(1 to "READY", 2 to "APPROVED", 3 to "UNREADABLE")) {
                old.execSQL(
                    "INSERT INTO book_file (id, document_uri, relative_path, file_name, format, " +
                        "size_bytes, last_modified_at, added_at) " +
                        "VALUES ($id, 'content://$id', 'a.epub', 'a.epub', 'EPUB', 10, 1, 1)"
                )
                old.execSQL(
                    "INSERT INTO review_item (file_id, status, proposal_source, " +
                        "proposed_title, needs_check, created_at, updated_at) " +
                        "VALUES ($id, '$status', 'FILE_ONLY', 'Overlord', 1, 1, 1)"
                )
            }
        }

        val database = openCurrentDatabase()

        val items = listOf(1L, 2L, 3L).map { checkNotNull(database.reviewDao().byFile(it)) }
        assertEquals(
            listOf(ReviewStatus.PENDING_LOOKUP, ReviewStatus.APPROVED, ReviewStatus.UNREADABLE),
            items.map { it.status }
        )
        assertEquals("Overlord", items.first().proposedTitle)
        assertEquals(true, items.first().needsCheck)
        database.close()
    }

    @Test
    fun `actualizar conserva las series y sus tomos`() = runBlocking {
        helper.createDatabase(DATABASE_NAME, 4).use { old ->
            old.execSQL(
                "INSERT INTO series (id, kind, primary_title, created_at) " +
                    "VALUES (7, 'LIGHT_NOVEL', 'Overlord', 1)"
            )
            old.execSQL(
                "INSERT INTO volume (id, series_id, number, cover_path, reading_status, " +
                    "created_at) VALUES (8, 7, 2, '/portada.jpg', 'READING', 1)"
            )
        }

        val database = openCurrentDatabase()

        val saved = database.seriesDao().shelf().single()
        assertEquals("Overlord", saved.series.primaryTitle)
        assertEquals(false, saved.series.isFavorite)
        val volume = saved.volumes.single().volume
        assertEquals(ReadingStatus.READING, volume.readingStatus)
        assertEquals("/portada.jpg", volume.coverPath)
        assertEquals(null, volume.spineColor)
        database.close()
    }

    @Test
    fun `actualizar vuelve a calcular los colores de cada tomo`() = runBlocking {
        helper.createDatabase(DATABASE_NAME, 5).use { old ->
            old.execSQL(
                "INSERT INTO series (id, kind, primary_title, created_at) " +
                    "VALUES (7, 'LIGHT_NOVEL', 'Overlord', 1)"
            )
            old.execSQL(
                "INSERT INTO volume (id, series_id, number, cover_path, spine_color, " +
                    "reading_status, created_at) " +
                    "VALUES (8, 7, 2, '/portada.jpg', 1915493, 'READING', 1)"
            )
        }

        val database = openCurrentDatabase()

        val volume = checkNotNull(database.seriesDao().volume(8))
        assertEquals("/portada.jpg", volume.coverPath)
        assertEquals(ReadingStatus.READING, volume.readingStatus)
        assertEquals(null, volume.spineColor)
        assertEquals(null, volume.accentColor)
        assertEquals(null, volume.statusChangedAt)
        database.close()
    }

    /** Room aplica las migraciones al abrirla, igual que al actualizar la app. */
    private fun openCurrentDatabase(): RaccoonTailDatabase = Room
        .databaseBuilder(
            RuntimeEnvironment.getApplication(),
            RaccoonTailDatabase::class.java,
            DATABASE_NAME
        ).build()
}
