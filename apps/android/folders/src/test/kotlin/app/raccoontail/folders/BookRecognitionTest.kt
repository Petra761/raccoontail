package app.raccoontail.folders

import app.raccoontail.data.book.testBookFinder
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.reading.testReadingPositions
import java.io.File
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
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

/** Recorridos completos: abrir, leer, mover y revisar, sin perder la página. */
@RunWith(RobolectricTestRunner::class)
class BookRecognitionTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val folders = WatchedFolderRepository(database, Clock.System)
    private val scanner = testScanner(context, database)
    private val positions = testReadingPositions(context, database)
    private val finder = testBookFinder(context, database)
    private lateinit var storage: FakeStorage

    @Before
    fun installStorage() {
        storage = FakeStorage.install(temporary.root)
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `abrir suelto un libro empezado en la carpeta sigue en su pagina`() = runBlocking {
        storage.write("Libros/a.epub")
        watchLibros()
        val inFolder = storage.fileUri("Libros", "Libros/a.epub")
        open(inFolder)
        positions.savePosition(inFolder, page(0.6))

        assertEquals(page(0.6), open(storage.looseUri("Libros/a.epub")))

        // Queda un solo registro: no hay nada que unir ni que pisar.
        scanner.scan()
        assertEquals(page(0.6), positions.position(inFolder))
        assertEquals(inFolder, positions.lastBook.first()?.uri)
    }

    @Test
    fun `un libro abierto suelto y movido a la carpeta conserva su pagina`() = runBlocking {
        val file = storage.write("Download/a.epub")
        watchLibros()
        val loose = storage.looseUri("Download/a.epub")
        open(loose)
        positions.savePosition(loose, page(0.6))

        // Antes de que ninguna revisión lo haya visto suelto.
        file.renameTo(File(temporary.root, "Libros/a.epub"))
        scanner.scan()

        assertEquals(page(0.6), positions.position(storage.fileUri("Libros", "Libros/a.epub")))
    }

    @Test
    fun `el lector abierto sigue guardando tras dos mudanzas`() = runBlocking {
        storage.write("Libros/a.epub")
        watchLibros()
        val first = storage.fileUri("Libros", "Libros/a.epub")
        open(first)
        move("Libros/a.epub", "Libros/b.epub")
        move("Libros/b.epub", "Libros/c.epub")

        // El lector solo conoce la primera dirección.
        positions.savePosition(first, page(0.8))

        val last = storage.fileUri("Libros", "Libros/c.epub")
        assertEquals(page(0.8), positions.position(last))
        assertEquals(last, positions.lastBook.first()?.uri)
    }

    @Test
    fun `un libro abierto suelto y unido a su carpeta sigue guardando si se muda`() = runBlocking {
        storage.write("Libros/a.epub")
        val loose = storage.looseUri("Libros/a.epub")
        open(loose)
        positions.savePosition(loose, page(0.1))
        watchLibros()
        move("Libros/a.epub", "Libros/b.epub")

        positions.savePosition(loose, page(0.8))

        assertEquals(page(0.8), positions.position(storage.fileUri("Libros", "Libros/b.epub")))
    }

    @Test
    fun `borrada la copia de la carpeta se puede abrir el original`() = runBlocking {
        storage.write("Download/a.epub", "libro")
        val copy = storage.write("Libros/a.epub", "libro")
        val original = storage.looseUri("Download/a.epub")
        open(original)
        positions.savePosition(original, page(0.6))
        watchLibros()
        copy.delete()
        scanner.scan()

        assertEquals(original, finder.find(original))

        assertEquals(page(0.6), positions.position(original))
        // "Seguir leyendo" también lleva al que existe.
        assertEquals(original, positions.lastBook.first()?.uri)
    }

    @Test
    fun `si no se puede leer en la carpeta se abre donde se abrio suelto`() = runBlocking {
        storage.write("Download/a.epub", "libro")
        val copy = storage.write("Libros/a.epub", "libro")
        val loose = storage.looseUri("Download/a.epub")
        open(loose)
        positions.savePosition(loose, page(0.6))
        val folderId = watchLibros()
        // Al quitar la carpeta, Android ya no deja leer con su permiso.
        folders.remove(folderId)
        copy.delete()

        val inFolder = checkNotNull(positions.lastBook.first()).uri
        assertEquals(loose, finder.find(inFolder))

        assertEquals(page(0.6), positions.position(inFolder))
    }

    @Test
    fun `otro libro en una direccion que quedo libre no hereda la pagina`() = runBlocking {
        storage.write("Download/a.epub", "tomo 2")
        watchLibros()
        val address = storage.looseUri("Download/a.epub")
        open(address)
        positions.savePosition(address, page(0.6))
        move("Download/a.epub", "Libros/tomo 2.epub")

        storage.write("Download/a.epub", "tomo 3")

        assertNull(open(address))
        positions.savePosition(address, page(0.1))
        assertEquals(
            page(0.6),
            positions.position(storage.fileUri("Libros", "Libros/tomo 2.epub"))
        )
    }

    /** Hace lo mismo que el lector al abrir un libro. Devuelve en qué página se abre. */
    private suspend fun open(uri: String): Locator? {
        finder.find(uri)
        val saved = positions.position(uri)
        positions.saveBookDetails(uri, "Libro")
        return saved
    }

    private suspend fun move(from: String, to: String) {
        File(temporary.root, from).renameTo(File(temporary.root, to))
        scanner.scan()
    }

    private suspend fun watchLibros(): Long {
        File(temporary.root, "Libros").mkdirs()
        val folderId = folders.add(storage.treeUri("Libros"), "Libros")
        scanner.scan()
        return folderId
    }

    private fun page(total: Double) = Locator(
        href = Url("cap1.xhtml")!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(totalProgression = total)
    )
}
