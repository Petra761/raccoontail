package app.raccoontail.data.database

import androidx.room.Room
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class RaccoonTailDatabaseTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val files = database.bookFileDao()
    private val progress = database.readingProgressDao()

    /** Para borrar filas: la app aún no tiene esas funciones. */
    private val sql: SupportSQLiteDatabase get() = database.openHelper.writableDatabase

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `un archivo sin carpeta ni huella se puede guardar`() = runBlocking {
        files.insert(fileRow())

        val file = files.byUri("content://libro-1")

        assertNotNull(file)
        assertNull(file?.folderId)
        assertNull(file?.fingerprint)
    }

    @Test
    fun `la huella de un archivo suelto caduca si el archivo cambia`() = runBlocking {
        files.insert(fileRow().copy(fingerprint = "huella"))

        files.updateLooseDetails("content://libro-1", "libro.epub", 100, null, null)
        assertEquals("huella", files.byUri("content://libro-1")?.fingerprint)

        files.updateLooseDetails("content://libro-1", "libro.epub", 101, null, null)
        assertNull(files.byUri("content://libro-1")?.fingerprint)
    }

    @Test
    fun `abrir un archivo de una carpeta no oculta a la revision que cambio`() = runBlocking {
        sql.execSQL(
            "INSERT INTO watched_folder (id, tree_uri, display_name, added_at) " +
                "VALUES (7, 'content://carpeta', 'Novelas', 1)"
        )
        files.insert(fileRow().copy(folderId = 7))

        files.updateLooseDetails("content://libro-1", "libro.epub", 999, null, null)

        assertEquals(100L, files.byUri("content://libro-1")?.sizeBytes)
    }

    @Test
    fun `quitar una serie conserva sus archivos`() = runBlocking {
        val seriesId = database.seriesDao().insert(seriesRow())
        val volumeId = database.seriesDao().insert(volumeRow(seriesId, 1.0))
        files.insert(fileRow(volumeId = volumeId))

        sql.execSQL("DELETE FROM series")

        assertEquals(emptyList<SeriesWithVolumes>(), database.seriesDao().observeAll().first())
        assertNotNull(files.byUri("content://libro-1"))
        assertNull(files.byUri("content://libro-1")?.volumeId)
    }

    @Test
    fun `quitar una carpeta conserva sus archivos y su progreso`() = runBlocking {
        sql.execSQL(
            "INSERT INTO watched_folder (id, tree_uri, display_name, added_at) " +
                "VALUES (7, 'content://carpeta', 'Novelas', 1)"
        )
        val fileId = files.insert(fileRow().copy(folderId = 7))
        progress.save(progressRow(fileId, readAt = Instant.fromEpochSeconds(5)))

        sql.execSQL("DELETE FROM watched_folder")

        assertNull(files.byUri("content://libro-1")?.folderId)
        assertNotNull(progress.byFile(fileId))
    }

    @Test
    fun `borrar un archivo borra su progreso`() = runBlocking {
        val fileId = files.insert(fileRow())
        progress.save(progressRow(fileId, readAt = Instant.fromEpochSeconds(5)))

        sql.execSQL("DELETE FROM book_file")

        assertNull(progress.byFile(fileId))
    }

    @Test
    fun `la coleccion sobrevive a cerrar la base de datos`() = runBlocking {
        val context = RuntimeEnvironment.getApplication()

        fun open() =
            Room.databaseBuilder(context, RaccoonTailDatabase::class.java, "prueba.db").build()

        val readAt = Instant.fromEpochMilliseconds(1_234)
        open().run {
            val seriesId = seriesDao().insert(seriesRow("Serie guardada"))
            seriesDao().insert(volumeRow(seriesId, 1.5))
            readingProgressDao().save(progressRow(bookFileDao().insert(fileRow()), readAt))
            close()
        }

        // Abrirla otra vez equivale a volver a abrir la app.
        open().run {
            val saved = seriesDao().observeAll().first().single()
            assertEquals("Serie guardada", saved.series.primaryTitle)
            assertEquals(1.5, saved.volumes.single().volume.number)
            val fileId = checkNotNull(bookFileDao().byUri("content://libro-1")).id
            assertEquals(readAt, readingProgressDao().byFile(fileId)?.updatedAt)
            close()
        }
    }
}
