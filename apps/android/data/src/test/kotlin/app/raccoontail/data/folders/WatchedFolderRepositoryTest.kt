package app.raccoontail.data.folders

import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.progressRow
import app.raccoontail.data.database.testDatabase
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val TREE_URI = "content://arbol/novelas"

@RunWith(RobolectricTestRunner::class)
class WatchedFolderRepositoryTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val folders = WatchedFolderRepository(database, Clock.System)
    private val files = FolderFilesRepository(database, Clock.System)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `una carpeta recien agregada tiene acceso y aun no se ha revisado`() = runBlocking {
        val folderId = folders.add(TREE_URI, "Novelas")

        assertEquals(
            listOf(WatchedFolder(folderId, TREE_URI, "Novelas", true, 0, null)),
            folders.folders.first()
        )
    }

    @Test
    fun `revisar una carpeta anota la fecha y le devuelve el acceso`() = runBlocking {
        val folderId = folders.add(TREE_URI, "Novelas")
        folders.markWithoutAccess(folderId)

        folders.markScanned(folderId)

        assertTrue(folders.all().single().hasAccess)
        assertNotNull(folders.all().single().lastScannedAt)
    }

    @Test
    fun `quitar una carpeta conserva el progreso`() = runBlocking {
        val folderId = folders.add(TREE_URI, "Novelas")
        val fileId = bookWithProgress(folderId)

        folders.remove(folderId)

        assertEquals(emptyList<WatchedFolder>(), folders.all())
        assertEquals(FilePresence.MISSING, database.bookFileDao().byUri(uri("a.epub"))?.presence)
        assertNotNull(database.readingProgressDao().byFile(fileId))

        // Agregarla otra vez lo deja todo como estaba.
        val newFolderId = folders.add(TREE_URI, "Novelas")
        assertTrue(files.confirmUnchanged(newFolderId, found("a.epub")))
        assertEquals(fileId, database.bookFileDao().byUri(uri("a.epub"))?.id)
        assertEquals(1, folders.all().single().bookCount)
    }

    @Test
    fun `quedarse sin acceso conserva el progreso`() = runBlocking {
        val folderId = folders.add(TREE_URI, "Novelas")
        val fileId = bookWithProgress(folderId)

        folders.markWithoutAccess(folderId)

        val folder = folders.all().single()
        assertFalse(folder.hasAccess)
        assertEquals(0, folder.bookCount)
        assertEquals(FilePresence.MISSING, database.bookFileDao().byUri(uri("a.epub"))?.presence)
        assertNotNull(database.readingProgressDao().byFile(fileId))
    }

    @Test
    fun `volver a elegir una carpeta cambia su direccion y queda por revisar`() = runBlocking {
        val folderId = folders.add(TREE_URI, "Novelas")
        folders.markScanned(folderId)
        folders.markWithoutAccess(folderId)

        folders.chooseAgain(folderId, "content://arbol/otra", "Otra")

        val folder = folders.all().single()
        assertEquals(folderId, folder.id)
        assertEquals("content://arbol/otra", folder.treeUri)
        assertEquals("Otra", folder.name)
        assertTrue(folder.hasAccess)
        assertNull(folder.lastScannedAt)
    }

    private suspend fun bookWithProgress(folderId: Long): Long {
        files.save(folderId, found("a.epub"), "huella-a")
        val fileId = checkNotNull(database.bookFileDao().byUri(uri("a.epub"))).id
        database.readingProgressDao().save(progressRow(fileId, Instant.fromEpochSeconds(5)))
        return fileId
    }
}
