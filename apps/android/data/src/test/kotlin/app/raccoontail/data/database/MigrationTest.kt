package app.raccoontail.data.database

import androidx.room.Room
import androidx.room.testing.MigrationTestHelper
import androidx.test.platform.app.InstrumentationRegistry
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

        // Room aplica las migraciones al abrirla, igual que al actualizar la app.
        val database =
            Room
                .databaseBuilder(
                    RuntimeEnvironment.getApplication(),
                    RaccoonTailDatabase::class.java,
                    DATABASE_NAME
                ).build()

        val file = checkNotNull(database.bookFileDao().byUri("content://libro"))
        assertEquals(3L, file.id)
        assertEquals(emptyList<String>(), database.previousAddressDao().ofFile(file.id))
        assertEquals(0.4, database.readingProgressDao().byFile(3)?.progression)
        database.close()
    }
}
