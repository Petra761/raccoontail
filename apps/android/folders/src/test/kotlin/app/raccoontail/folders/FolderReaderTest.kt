package app.raccoontail.folders

import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class FolderReaderTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private lateinit var storage: FakeStorage
    private val reader = FolderReader(RuntimeEnvironment.getApplication())

    @Before
    fun installStorage() {
        storage = FakeStorage.install(temporary.root)
    }

    @Test
    fun `encuentra los EPUB de las subcarpetas`() = runBlocking {
        storage.write("Libros/suelto.epub", "1234")
        storage.write("Libros/Makeine/Tomo 1/M4K3INE001.EPUB")
        storage.write("Libros/Makeine/portada.jpg")
        storage.write("Otra/fuera.epub")

        val listing = list("Libros")

        assertTrue(listing.complete)
        assertEquals(
            setOf("suelto.epub", "Makeine/Tomo 1/M4K3INE001.EPUB"),
            listing.files.map { it.relativePath }.toSet()
        )
        val loose = listing.files.single { it.name == "suelto.epub" }
        assertEquals(4L, loose.sizeBytes)
        assertEquals(storage.fileUri("Libros", "Libros/suelto.epub"), loose.uri)
    }

    @Test
    fun `se salta lo oculto y la papelera`() = runBlocking {
        storage.write("Libros/.trashed-1766-borrado.epub")
        storage.write("Libros/.cache/copia.epub")

        assertEquals(emptyList<Any>(), list("Libros").files)
    }

    @Test
    fun `una carpeta que no se puede leer queda sin acceso`() = runBlocking {
        assertEquals(FolderListing.NoAccess, reader.list(storage.treeUri("No existe")))
        assertNull(reader.name(storage.treeUri("No existe")))

        storage.write("Libros/a.epub")
        storage.forbidden += "Libros"
        assertEquals(FolderListing.NoAccess, reader.list(storage.treeUri("Libros")))
    }

    @Test
    fun `si falla una subcarpeta la lista queda incompleta`() = runBlocking {
        storage.write("Libros/a.epub")
        storage.write("Libros/Privada/b.epub")
        storage.forbidden += "Libros/Privada"

        val listing = list("Libros")

        assertFalse(listing.complete)
        assertEquals(listOf("a.epub"), listing.files.map { it.name })
    }

    private suspend fun list(path: String) =
        reader.list(storage.treeUri(path)) as FolderListing.Listed
}
