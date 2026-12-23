package app.raccoontail.folders

import app.raccoontail.data.database.newBooks
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.folders.FolderFilesRepository
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.reading.testReadingPositions
import java.io.File
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FolderScannerTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val folders = WatchedFolderRepository(database, Clock.System)
    private val scanner = testScanner(context, database)
    private lateinit var storage: FakeStorage

    @Before
    fun installStorage() {
        storage = FakeStorage.install(temporary.root)
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `encuentra los libros y la segunda vez no abre ninguno`() = runBlocking {
        storage.write("Libros/a.epub")
        storage.write("Libros/Serie/b.epub")
        watch("Libros")

        assertEquals(2, scanner.scan())
        assertEquals(listOf("a.epub", "b.epub"), newBooks())
        assertEquals(2, folders.all().single().bookCount)
        assertNotNull(folders.all().single().lastScannedAt)
        assertEquals(ScanProgress.Idle, scanner.progress.value)

        val opened = storage.opened
        assertEquals(0, scanner.scan())
        assertEquals(opened, storage.opened)
    }

    @Test
    fun `mover y renombrar un libro entre dos carpetas conserva su progreso`() = runBlocking {
        val file = storage.write("Libros/a.epub", "contenido del libro")
        // La carpeta de destino se revisa antes que la de origen.
        File(temporary.root, "Archivo").mkdirs()
        watch("Archivo")
        watch("Libros")
        scanner.scan()
        val fileId = readBook(storage.fileUri("Libros", "Libros/a.epub"))

        assertTrue(file.renameTo(File(temporary.root, "Archivo/tomo 1.epub")))
        assertEquals(0, scanner.scan())

        val moved = storage.fileUri("Archivo", "Archivo/tomo 1.epub")
        assertEquals(fileId, database.bookFileDao().atUri(moved)?.id)
        assertNotNull(database.readingProgressDao().byFile(fileId))
        assertEquals(listOf("tomo 1.epub"), newBooks())
    }

    @Test
    fun `mover un libro con el lector abierto sigue guardando en el mismo sitio`() = runBlocking {
        val positions = testReadingPositions(context, database)
        val file = storage.write("Libros/a.epub", "contenido del libro")
        watch("Libros")
        scanner.scan()
        val oldUri = storage.fileUri("Libros", "Libros/a.epub")
        positions.savePosition(oldUri, page(0.1))

        assertTrue(file.renameTo(File(temporary.root, "Libros/b.epub")))
        scanner.scan()
        positions.savePosition(oldUri, page(0.8))
        scanner.scan()

        val newUri = storage.fileUri("Libros", "Libros/b.epub")
        assertEquals(page(0.8), positions.position(newUri))
        assertEquals(newUri, positions.lastBook.first()?.uri)
        assertEquals(1, folders.all().single().bookCount)
    }

    @Test
    fun `un libro abierto suelto se une al de la carpeta`() = runBlocking {
        val positions = testReadingPositions(context, database)
        storage.write("Libros/a.epub", "contenido del libro")
        val looseUri = storage.looseUri("Libros/a.epub")
        positions.savePosition(looseUri, page(0.4))
        watch("Libros")

        assertEquals(1, scanner.scan())

        val folderUri = storage.fileUri("Libros", "Libros/a.epub")
        assertEquals(page(0.4), positions.position(folderUri))
        assertEquals(page(0.4), positions.position(looseUri))
        assertEquals(listOf("a.epub"), newBooks())
    }

    @Test
    fun `un archivo ilegible no detiene la revision y despues se vuelve a intentar`() =
        runBlocking {
            storage.write("Libros/a.epub")
            storage.write("Libros/b.epub")
            watch("Libros")
            storage.forbidden += "Libros/a.epub"

            assertEquals(1, scanner.scan())
            assertEquals(listOf("b.epub"), newBooks())

            storage.forbidden.clear()
            assertEquals(1, scanner.scan())
            assertEquals(listOf("a.epub", "b.epub"), newBooks())
        }

    @Test
    fun `un archivo a medio copiar espera a la siguiente revision`() = runBlocking {
        storage.write("Libros/a.epub")
        watch("Libros")
        storage.missingBytes = 2

        assertEquals(0, scanner.scan())

        storage.missingBytes = 0
        assertEquals(1, scanner.scan())
    }

    @Test
    fun `si falla una subcarpeta no se da ningun libro por perdido`() = runBlocking {
        storage.write("Libros/Serie/a.epub")
        watch("Libros")
        scanner.scan()
        storage.forbidden += "Libros/Serie"

        scanner.scan()

        assertTrue(folders.all().single().hasAccess)
        assertEquals(1, folders.all().single().bookCount)
    }

    @Test
    fun `una carpeta sin acceso se recupera sola cuando vuelve`() = runBlocking {
        storage.write("Libros/a.epub")
        storage.write("Tarjeta/b.epub")
        watch("Libros")
        watch("Tarjeta")
        scanner.scan()
        val fileId = readBook(storage.fileUri("Tarjeta", "Tarjeta/b.epub"))

        storage.forbidden += "Tarjeta"
        scanner.scan()

        // La otra carpeta se revisa igual.
        assertEquals(listOf(true, false), folders.all().map { it.hasAccess })
        assertEquals(listOf("a.epub"), newBooks())

        storage.forbidden.clear()
        scanner.scan()

        assertEquals(listOf(true, true), folders.all().map { it.hasAccess })
        assertEquals(listOf("a.epub", "b.epub"), newBooks())
        assertNotNull(database.readingProgressDao().byFile(fileId))
    }

    @Test
    fun `quitar una carpeta mientras se revisa no hace fallar la revision`() = runBlocking {
        val files = FolderFilesRepository(database, Clock.System)
        val folderId = watch("Libros")
        storage.write("Libros/a.epub")
        val listing =
            FolderReader(context).list(storage.treeUri("Libros")) as FolderListing.Listed

        folders.remove(folderId)

        assertFalse(files.save(folderId, listing.files.single(), "huella"))
        assertEquals(emptyList<String>(), newBooks())
    }

    private suspend fun watch(path: String): Long {
        File(temporary.root, path).mkdirs()
        return folders.add(storage.treeUri(path), path)
    }

    private suspend fun newBooks() = database.newBooks.first().map { it.fileName }.sorted()

    /** Deja progreso en el libro y devuelve su número. */
    private suspend fun readBook(uri: String): Long {
        val fileId = checkNotNull(database.bookFileDao().atUri(uri)).id
        database.readingProgressDao().save(progress(fileId))
        return fileId
    }

    private fun page(total: Double) = Locator(
        href = Url("cap1.xhtml")!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(totalProgression = total)
    )
}
