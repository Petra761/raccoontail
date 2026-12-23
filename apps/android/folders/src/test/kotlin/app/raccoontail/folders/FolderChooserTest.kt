package app.raccoontail.folders

import app.raccoontail.data.database.newBooks
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.folders.WatchedFolderRepository
import java.io.File
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FolderChooserTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val folders = WatchedFolderRepository(database, Clock.System)
    private val chooser =
        FolderChooser(context, folders, FolderReader(context), FolderScans(context))
    private lateinit var storage: FakeStorage

    @Before
    fun start() {
        storage = FakeStorage.install(temporary.root)
        startTestWorkManager(context, testScanner(context, database))
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `agregar una carpeta guarda el permiso de lectura y la revisa`() = runBlocking {
        storage.write("Libros/a.epub")

        assertEquals(AddFolderResult.Added, chooser.add(treeUri("Libros")))

        assertEquals("a.epub", database.newBooks.first { it.isNotEmpty() }.single().fileName)
        assertEquals(listOf("Libros"), folders.all().map { it.name })
        assertEquals(listOf(treeUri("Libros")), permissions())
    }

    @Test
    fun `una carpeta que no se puede leer no se agrega`() = runBlocking {
        assertEquals(AddFolderResult.NoPermission, chooser.add(storage.treeUri("No existe")))

        assertEquals(emptyList<Any>(), folders.all())
        assertEquals(emptyList<String>(), permissions())
    }

    @Test
    fun `una carpeta dentro de otra vigilada no se agrega`() = runBlocking {
        chooser.add(treeUri("Libros"))

        assertEquals(
            AddFolderResult.AlreadyIncluded("Libros"),
            chooser.add(treeUri("Libros/Makeine"))
        )
        assertEquals(AddFolderResult.AlreadyIncluded("Libros"), chooser.add(treeUri("Libros")))

        assertEquals(listOf(treeUri("Libros")), folders.all().map { it.treeUri })
        assertEquals(listOf(treeUri("Libros")), permissions())
    }

    @Test
    fun `una carpeta que contiene a otra vigilada la reemplaza`() = runBlocking {
        storage.write("Libros/Makeine/a.epub")
        chooser.add(treeUri("Libros/Makeine"))
        database.newBooks.first { it.isNotEmpty() }
        val oldUri = storage.fileUri("Libros/Makeine", "Libros/Makeine/a.epub")
        val fileId = checkNotNull(database.bookFileDao().atUri(oldUri)).id
        database.readingProgressDao().save(progress(fileId))

        assertEquals(AddFolderResult.Added, chooser.add(treeUri("Libros")))

        val book = database.newBooks.first {
            it.singleOrNull()?.watchedFolderName == "Libros"
        }.single()
        assertEquals("Makeine/a.epub", book.relativePath)
        assertEquals(fileId, database.bookFileDao().atUri(book.uri)?.id)
        assertNotNull(database.readingProgressDao().byFile(fileId))
        assertEquals(listOf(treeUri("Libros")), permissions())
    }

    @Test
    fun `volver a elegir una carpeta sin acceso la recupera`() = runBlocking {
        storage.write("Nueva/a.epub")
        chooser.add(treeUri("Libros"))
        val folderId = loseAccess()

        assertEquals(AddFolderResult.Added, chooser.chooseAgain(folderId, treeUri("Nueva")))

        assertEquals("a.epub", database.newBooks.first { it.isNotEmpty() }.single().fileName)
        assertEquals(folderId, folders.all().single().id)
        assertEquals(listOf(treeUri("Nueva")), permissions())
    }

    @Test
    fun `agregar otra vez una carpeta sin acceso la recupera sin repetirla`() = runBlocking {
        chooser.add(treeUri("Libros"))
        val folderId = loseAccess()

        assertEquals(AddFolderResult.Added, chooser.add(treeUri("Libros")))

        assertEquals(folderId, folders.all().single().id)
        assertEquals(listOf(treeUri("Libros")), permissions())
    }

    @Test
    fun `quitar una carpeta suelta su permiso`() = runBlocking {
        chooser.add(treeUri("Libros"))

        chooser.remove(folders.all().single())

        assertNull(folders.all().singleOrNull())
        assertEquals(emptyList<String>(), permissions())
    }

    /** Deja sin acceso la única carpeta, cuando ya acabó la revisión que pide agregarla. */
    private suspend fun loseAccess(): Long {
        val folder = folders.folders.first { it.single().lastScannedAt != null }.single()
        folders.markWithoutAccess(folder.id)
        return folder.id
    }

    /** Dirección de una carpeta que existe, con el permiso que da el selector. */
    private fun treeUri(path: String): String {
        File(temporary.root, path).mkdirs()
        return storage.treeUri(path)
    }

    private fun permissions() =
        context.contentResolver.persistedUriPermissions.map { it.uri.toString() }
}
