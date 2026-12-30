package app.raccoontail.data.backup

import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import java.io.File
import java.io.IOException
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class AutomaticBackupTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val reinstalled = testDatabase(context)
    private val file = File(context.filesDir, "auto-backup/raccoontail.zip")

    @After
    fun closeDatabases() {
        database.close()
        reinstalled.close()
    }

    @Test
    fun `al reinstalar se recupera la coleccion`() = runBlocking {
        addBook()
        automatic(database).write()
        uninstall()

        val after = automatic(reinstalled)
        assertTrue(after.isRestoring.value)
        after.restore()

        assertFalse(after.isRestoring.value)
        assertEquals(1, reinstalled.seriesDao().shelf().size)
    }

    @Test
    fun `lo que se quita despues no vuelve al abrir otra vez`() = runBlocking {
        addBook()
        automatic(database).write()
        uninstall()
        automatic(reinstalled).restore()
        reinstalled.seriesDao().delete(reinstalled.seriesDao().shelf().single().series.id)

        val nextTime = automatic(reinstalled)
        assertFalse(nextTime.isRestoring.value)
        nextTime.restore()

        assertTrue(reinstalled.seriesDao().shelf().isEmpty())
    }

    @Test
    fun `en una instalacion nueva no hay nada que recuperar`() = runBlocking {
        val automatic = automatic(database)

        assertFalse(automatic.isRestoring.value)
        automatic.restore()
        automatic.write()

        assertFalse("Una biblioteca vacía no se respalda", file.exists())
    }

    @Test
    fun `solo se escribe si algo cambio`() = runBlocking {
        addBook()
        val automatic = automatic(database)
        automatic.write()
        file.setLastModified(1_000)

        automatic.write()
        assertEquals(1_000, file.lastModified())

        addBook(title = "Otra", fingerprint = "b")
        automatic.write()
        assertTrue(file.lastModified() > 1_000)
    }

    @Test
    fun `si no se pudo guardar se intenta otra vez aunque nada cambie`() = runBlocking {
        addBook()
        val automatic = automatic(database)
        automatic.write()
        val previous = file.readBytes()
        addBook(title = "Otra", fingerprint = "b")

        // Una carpeta con algo dentro ocupa su sitio.
        file.delete()
        File(file, "algo").mkdirs()
        assertTrue(runCatching { automatic.write() }.exceptionOrNull() is IOException)
        file.deleteRecursively()
        file.writeBytes(previous)

        automatic.write()
        assertFalse(previous.contentEquals(file.readBytes()))
    }

    @Test
    fun `antes de escribir se suma lo que devolvio Android`() = runBlocking {
        addBook()
        automatic(database).write()
        uninstall()

        automatic(reinstalled).write()

        assertEquals(1, reinstalled.seriesDao().shelf().size)
    }

    @Test
    fun `un archivo dañado no impide abrir la app`() = runBlocking {
        file.parentFile?.mkdirs()
        file.writeText("roto")
        val automatic = automatic(database)

        automatic.restore()

        assertFalse(automatic.isRestoring.value)
    }

    /** Android devuelve la carpeta, pero no la nota. */
    private fun uninstall() {
        context.noBackupFilesDir.deleteRecursively()
        context.noBackupFilesDir.mkdirs()
    }

    private fun automatic(database: RaccoonTailDatabase): AutomaticBackup {
        val backups = TestBackups(context, database)
        return AutomaticBackup(context, backups.repository, backups.archive)
    }

    private suspend fun addBook(title: String = "Overlord", fingerprint: String = "a") {
        val seriesId = database.seriesDao().insert(seriesRow(title))
        val volumeId = database.seriesDao().insert(volumeRow(seriesId, 1.0))
        database.bookFileDao().insert(
            fileRow("content://$fingerprint", volumeId).copy(fingerprint = fingerprint)
        )
    }
}
