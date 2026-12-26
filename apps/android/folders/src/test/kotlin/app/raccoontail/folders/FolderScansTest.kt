package app.raccoontail.folders

import androidx.work.WorkManager
import app.raccoontail.data.database.newBooks
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.folders.WatchedFolderRepository
import kotlin.time.Clock
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FolderScansTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val folders = WatchedFolderRepository(database, Clock.System)
    private val scans = FolderScans(context)
    private lateinit var storage: FakeStorage

    /** Cuántos libros había cuando se avisó del final de cada búsqueda. */
    private val booksAfterScan = mutableListOf<Int>()

    @Before
    fun start() {
        storage = FakeStorage.install(temporary.root)
        startTestWorkManager(context, testScanner(context, database)) {
            booksAfterScan += database.newBooks.first().size
        }
    }

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `buscar ahora dice cuantos libros nuevos hay`() = runBlocking {
        storage.write("Libros/a.epub")
        storage.write("Libros/b.epub")
        folders.add(storage.treeUri("Libros"), "Libros")

        assertEquals(2, scans.scanNow())
        assertEquals(0, scans.scanNow())
        // Al terminar cada búsqueda se importan los libros que ya están guardados.
        assertEquals(listOf(2, 2), booksAfterScan)
    }

    @Test
    fun `la revision diaria solo corre mientras carga y no se repite`() = runBlocking {
        scans.onAppOpened()
        scans.onAppOpened()

        val daily =
            WorkManager
                .getInstance(context)
                .getWorkInfosForUniqueWorkFlow(DAILY_SCAN)
                .first { it.isNotEmpty() }
                .single()
        assertTrue(daily.constraints.requiresCharging())
    }

    @Test
    fun `abrir la app revisa las carpetas`() = runBlocking {
        storage.write("Libros/a.epub")
        folders.add(storage.treeUri("Libros"), "Libros")

        scans.onAppOpened()

        assertEquals("a.epub", database.newBooks.first { it.isNotEmpty() }.single().fileName)
    }
}
