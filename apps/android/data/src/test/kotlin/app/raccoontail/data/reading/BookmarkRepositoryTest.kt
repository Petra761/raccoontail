package app.raccoontail.data.reading

import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.testDatabase
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val SPANISH = "content://libros/tomo%201.epub"
private const val ENGLISH = "content://libros/volume%201.epub"

@RunWith(RobolectricTestRunner::class)
class BookmarkRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private var now = Instant.fromEpochSeconds(100)
    private val clock =
        object : Clock {
            override fun now() = now
        }
    private val repository = testBookmarks(context, database, clock)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `salen en el orden del libro y no en el que se pusieron`() = runBlocking {
        repository.add(SPANISH, page(0.8), "Se levantó")
        repository.add(SPANISH, page(0.1), "Se buscan ideas")
        repository.add(SPANISH, page(0.5), null)

        val bookmarks = repository.observe(SPANISH).first()

        assertEquals(listOf(page(0.1), page(0.5), page(0.8)), bookmarks.map { it.locator })
        assertEquals(listOf("Se buscan ideas", null, "Se levantó"), bookmarks.map { it.label })
    }

    @Test
    fun `cada archivo tiene los suyos`() = runBlocking {
        repository.add(SPANISH, page(0.1), "Hola")
        repository.add(ENGLISH, page(0.2), "Hello")

        assertEquals(listOf("Hola"), repository.observe(SPANISH).first().map { it.label })
        assertEquals(listOf("Hello"), repository.observe(ENGLISH).first().map { it.label })
    }

    @Test
    fun `se puede marcar un archivo suelto que la app no conocia`() = runBlocking {
        assertEquals(emptyList<Bookmark>(), repository.observe(SPANISH).first())

        repository.add(SPANISH, page(0.1), "Hola")

        assertEquals(1, repository.observe(SPANISH).first().size)
        assertEquals("tomo 1.epub", database.bookFileDao().byUri(SPANISH)?.fileName)
    }

    @Test
    fun `los quitados vuelven con su fecha`() = runBlocking {
        repository.add(SPANISH, page(0.1), "Uno")
        repository.add(SPANISH, page(0.2), "Dos")
        repository.add(SPANISH, page(0.3), "Tres")
        val before = repository.observe(SPANISH).first()

        repository.remove(before.take(2))
        assertEquals(listOf("Tres"), repository.observe(SPANISH).first().map { it.label })

        now = Instant.fromEpochSeconds(900)
        repository.restore(SPANISH, before.take(2))
        assertEquals(before, repository.observe(SPANISH).first())

        // Tocar "Deshacer" dos veces no los duplica.
        repository.restore(SPANISH, before.take(2))
        assertEquals(before, repository.observe(SPANISH).first())
    }

    @Test
    fun `conserva los datos propios de la posicion`() = runBlocking {
        val exact =
            Locator(
                href = Url("cap1.xhtml")!!,
                mediaType = MediaType.XHTML,
                locations = Locator.Locations(
                    progression = 0.25,
                    otherLocations = mapOf("textPosition" to 1234)
                ),
                text = Locator.Text(before = "Dijo: ", highlight = "«Se buscan ideas»")
            )
        repository.add(SPANISH, exact, "Se buscan ideas")

        assertEquals(exact, repository.observe(SPANISH).first().single().locator)
    }

    @Test
    fun `un marcador que no se entiende no rompe la lista`() = runBlocking {
        val fileId = database.bookFileDao().insert(fileRow(uri = SPANISH))
        database.bookmarkDao().insert(
            BookmarkEntity(
                fileId = fileId,
                locatorJson = "nada",
                createdAt = now
            )
        )
        repository.add(SPANISH, page(0.4), "Bueno")

        assertEquals(listOf("Bueno"), repository.observe(SPANISH).first().map { it.label })
    }

    private fun page(progress: Double) = Locator(
        href = Url("cap1.xhtml")!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(progression = progress, totalProgression = progress)
    )
}
