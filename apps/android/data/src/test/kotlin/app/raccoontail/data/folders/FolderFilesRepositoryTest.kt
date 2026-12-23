package app.raccoontail.data.folders

import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.newBooks
import app.raccoontail.data.database.progressRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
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

private const val LOOSE_URI = "content://descargas/12"

@RunWith(RobolectricTestRunner::class)
class FolderFilesRepositoryTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val dao = database.bookFileDao()
    private val progressDao = database.readingProgressDao()
    private val folders = WatchedFolderRepository(database, Clock.System)
    private val files = FolderFilesRepository(database, Clock.System)

    private val folderId = runBlocking { folders.add("content://arbol/novelas", "Novelas") }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `un archivo desconocido entra como nuevo`() = runBlocking {
        assertFalse(files.confirmUnchanged(folderId, found("a.epub")))

        assertTrue(files.save(folderId, found("Serie/a.epub"), "huella-a"))

        assertEquals(
            Triple(uri("Serie/a.epub"), "Novelas", "Serie/a.epub"),
            database.newBooks.first().single().let {
                Triple(it.uri, it.watchedFolderName, it.relativePath)
            }
        )
    }

    @Test
    fun `volver a verlo no lo repite`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")

        assertTrue(files.confirmUnchanged(folderId, found("a.epub")))

        assertFalse(files.save(folderId, found("a.epub"), "huella-a"))
        assertEquals(1, database.newBooks.first().size)
    }

    @Test
    fun `un archivo movido conserva su progreso`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        val before = file("a.epub")
        progressDao.save(progressRow(before.id, Instant.fromEpochSeconds(5)))

        files.markMissing(folderId, foundUris = setOf(uri("Serie/tomo 1.epub")))
        assertFalse(files.save(folderId, found("Serie/tomo 1.epub"), "huella-a"))

        val after = file("Serie/tomo 1.epub")
        assertEquals(before.id, after.id)
        assertEquals("tomo 1.epub", after.fileName)
        assertEquals("Serie/tomo 1.epub", after.relativePath)
        assertEquals(before.id, dao.byUri(uri("a.epub"))?.id)
        assertEquals(FilePresence.PRESENT, after.presence)
        assertNull(after.missingSince)
        assertNotNull(progressDao.byFile(after.id))
    }

    @Test
    fun `un archivo cambiado en su lugar conserva su progreso y recibe otra huella`() =
        runBlocking {
            files.save(folderId, found("a.epub"), "huella-a")
            val fileId = file("a.epub").id
            progressDao.save(progressRow(fileId, Instant.fromEpochSeconds(5)))

            val changed = found("a.epub").copy(sizeBytes = 999)
            assertFalse(files.confirmUnchanged(folderId, changed))
            assertFalse(files.save(folderId, changed, "huella-b"))

            assertEquals(fileId, file("a.epub").id)
            assertEquals("huella-b", file("a.epub").fingerprint)
            assertEquals(999L, file("a.epub").sizeBytes)
            assertNotNull(progressDao.byFile(fileId))
        }

    @Test
    fun `un archivo que ya no esta queda como no encontrado y si vuelve deja de estarlo`() =
        runBlocking {
            files.save(folderId, found("a.epub"), "huella-a")
            files.save(folderId, found("b.epub"), "huella-b")

            files.markMissing(folderId, foundUris = setOf(uri("b.epub")))

            assertEquals(FilePresence.MISSING, file("a.epub").presence)
            assertNotNull(file("a.epub").missingSince)
            assertEquals(listOf("b.epub"), database.newBooks.first().map { it.fileName })

            assertTrue(files.confirmUnchanged(folderId, found("a.epub")))

            assertEquals(FilePresence.PRESENT, file("a.epub").presence)
            assertNull(file("a.epub").missingSince)
        }

    @Test
    fun `un archivo suelto se une al de la carpeta la primera vez que se encuentra`() =
        runBlocking {
            val looseId = dao.insert(fileRow(LOOSE_URI))
            progressDao.save(progressRow(looseId, Instant.fromEpochSeconds(5)))
            assertEquals(listOf(LOOSE_URI), files.looseWithoutFingerprint())
            files.saveFingerprint(LOOSE_URI, "huella-a")

            // Cuenta como nuevo: hasta ahora no estaba en la lista.
            assertTrue(files.save(folderId, found("a.epub"), "huella-a"))

            assertEquals(looseId, file("a.epub").id)
            assertEquals(looseId, dao.byUri(LOOSE_URI)?.id)
            assertEquals(1, database.newBooks.first().size)
            assertEquals(emptyList<String>(), files.looseWithoutFingerprint())
        }

    @Test
    fun `un archivo suelto se une al que la carpeta ya conocia`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        val folderFileId = file("a.epub").id
        progressDao.save(progressRow(folderFileId, Instant.fromEpochSeconds(5)))
        database.bookmarkDao().insert(bookmark(folderFileId, "del de la carpeta"))
        // Después se abre el mismo libro con "Abrir EPUB" y se avanza.
        val looseId = dao.insert(fileRow(LOOSE_URI).copy(fingerprint = "huella-a"))
        progressDao.save(progressRow(looseId, Instant.fromEpochSeconds(9)))
        database.bookmarkDao().insert(bookmark(looseId, "del suelto"))

        files.joinTwins()

        // La dirección suelta lleva ahora al archivo de la carpeta.
        assertEquals(folderFileId, dao.byUri(LOOSE_URI)?.id)
        assertEquals(uri("a.epub"), dao.byUri(LOOSE_URI)?.documentUri)
        assertEquals(
            Instant.fromEpochSeconds(9),
            progressDao.byFile(folderFileId)?.updatedAt
        )
        assertEquals(
            setOf("del de la carpeta", "del suelto"),
            database.bookmarkDao().byFile(folderFileId).map { it.label }.toSet()
        )
    }

    @Test
    fun `al unir dos archivos no se pisa un progreso mas reciente`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        val folderFileId = file("a.epub").id
        progressDao.save(progressRow(folderFileId, Instant.fromEpochSeconds(9)))
        val looseId = dao.insert(fileRow(LOOSE_URI).copy(fingerprint = "huella-a"))
        progressDao.save(progressRow(looseId, Instant.fromEpochSeconds(5)))

        files.joinTwins()

        assertEquals(
            Instant.fromEpochSeconds(9),
            progressDao.byFile(folderFileId)?.updatedAt
        )
    }

    @Test
    fun `al unir dos archivos se puede volver a la pagina mas avanzada`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        val folderFileId = file("a.epub").id
        progressDao.save(
            progressRow(folderFileId, Instant.fromEpochSeconds(5))
                .copy(locatorJson = "pagina 60", progression = 0.6)
        )
        val looseId = dao.insert(fileRow(LOOSE_URI).copy(fingerprint = "huella-a"))
        progressDao.save(
            progressRow(looseId, Instant.fromEpochSeconds(9))
                .copy(locatorJson = "pagina 1", progression = 0.0)
        )

        files.joinTwins()

        val progress = progressDao.byFile(folderFileId)
        assertEquals("pagina 1", progress?.locatorJson)
        assertEquals("pagina 60", progress?.returnLocatorJson)
    }

    @Test
    fun `al unir dos archivos se conservan las direcciones anteriores de los dos`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        val loose = fileRow("content://descargas/vieja").copy(fingerprint = "huella-a")
        dao.move(loose.copy(id = dao.insert(loose)), newUri = LOOSE_URI)

        files.joinTwins()

        val inFolder = file("a.epub").id
        assertEquals(inFolder, dao.byUri(LOOSE_URI)?.id)
        assertEquals(inFolder, dao.byUri("content://descargas/vieja")?.id)
    }

    @Test
    fun `borrar el original despues de copiarlo pasa el progreso y el tomo a la copia`() =
        runBlocking {
            val volumeId = approvedVolume()
            files.save(folderId, found("a.epub"), "huella-a")
            val original = file("a.epub")
            dao.update(original.copy(volumeId = volumeId))
            progressDao.save(progressRow(original.id, Instant.fromEpochSeconds(5)))
            files.save(folderId, found("Serie/a.epub"), "huella-a")
            files.joinTwins()
            assertEquals(2, folders.all().single().bookCount)

            files.markMissing(folderId, foundUris = setOf(uri("Serie/a.epub")))
            files.joinTwins()

            val copy = file("Serie/a.epub")
            assertEquals(original.id, copy.id)
            assertEquals(volumeId, copy.volumeId)
            assertEquals(FilePresence.PRESENT, copy.presence)
            assertNotNull(progressDao.byFile(copy.id))
            assertEquals(1, folders.all().single().bookCount)
        }

    @Test
    fun `dos archivos de tomos distintos no se unen`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        dao.update(file("a.epub").copy(volumeId = approvedVolume()))
        files.save(folderId, found("b.epub"), "huella-a")
        dao.update(file("b.epub").copy(volumeId = approvedVolume()))

        files.markMissing(folderId, foundUris = setOf(uri("b.epub")))
        files.joinTwins()

        assertEquals(FilePresence.MISSING, file("a.epub").presence)
        assertEquals(FilePresence.PRESENT, file("b.epub").presence)
    }

    @Test
    fun `dos copias presentes siguen siendo dos archivos`() = runBlocking {
        files.save(folderId, found("a.epub"), "huella-a")
        assertTrue(files.save(folderId, found("copia.epub"), "huella-a"))

        files.joinTwins()

        assertEquals(2, database.newBooks.first().size)
    }

    @Test
    fun `la lista de nuevos no incluye ignorados ni aprobados ni no encontrados`() = runBlocking {
        listOf("nuevo", "ignorado", "aprobado", "perdido").forEach {
            files.save(folderId, found("$it.epub"), "huella-$it")
        }
        dao.update(file("ignorado.epub").copy(ignoredReason = IgnoreReason.DUPLICATE))
        dao.update(file("aprobado.epub").copy(volumeId = approvedVolume()))
        files.markMissing(
            folderId,
            foundUris = listOf("nuevo", "ignorado", "aprobado").map { uri("$it.epub") }.toSet()
        )

        assertEquals(listOf("nuevo.epub"), database.newBooks.first().map { it.fileName })
    }

    private suspend fun approvedVolume(): Long {
        val seriesId = database.seriesDao().insert(seriesRow())
        return database.seriesDao().insert(volumeRow(seriesId, 1.0))
    }

    private suspend fun file(path: String): BookFileEntity = checkNotNull(dao.byUri(uri(path)))

    private fun bookmark(fileId: Long, label: String) = BookmarkEntity(
        fileId = fileId,
        locatorJson = "{}",
        label = label,
        createdAt = Instant.fromEpochSeconds(1)
    )
}

internal fun uri(path: String) = "content://arbol/novelas/$path"

internal fun found(path: String) = FoundFile(
    uri = uri(path),
    name = path.substringAfterLast('/'),
    relativePath = path,
    sizeBytes = 100,
    modifiedAt = Instant.fromEpochSeconds(1)
)
