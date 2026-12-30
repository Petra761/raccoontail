package app.raccoontail.data.series

import app.raccoontail.data.database.WatchedFolderEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.progressRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfVolume
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class SeriesRepositoryTest {
    private val database = testDatabase(RuntimeEnvironment.getApplication())
    private val dao = database.seriesDao()
    private val repository = SeriesRepository(database)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `las series llegan con sus tomos y su ultima lectura`() = runBlocking {
        val readAt = Instant.fromEpochSeconds(50)
        val fileId = database.bookFileDao().insert(fileRow())
        database.readingProgressDao().save(progressRow(fileId, readAt))
        val seriesId = dao.insert(seriesRow("Serie A"))
        // El tomo 2 se guardó antes: llegan en orden de lectura, no de entrada.
        dao.insert(volumeRow(seriesId, 2.0))
        val volumeId =
            dao.insert(volumeRow(seriesId, 1.0, ReadingStatus.READING, lastReadFileId = fileId))
        database.bookFileDao().updateVolume(fileId, volumeId)

        val series = repository.shelf.first().single()

        assertEquals("Serie A", series.title)
        assertEquals(SeriesKind.LIGHT_NOVEL, series.kind)
        val (first, second) = series.volumes
        assertEquals(1.0, first.number)
        assertEquals(ReadingStatus.READING, first.status)
        assertEquals(readAt, first.lastReadAt)
        assertEquals(2.0, second.number)
        assertNull(second.lastReadAt)
    }

    @Test
    fun `el estante trae autores, archivo leido y fecha de entrada`() = runBlocking {
        val seriesId = dao.insert(seriesRow())
        val volumeId = dao.insert(volumeRow(seriesId, 1.0))
        val fileId = database.bookFileDao().insert(fileRow(volumeId = volumeId))
        dao.updateLastReadFile(volumeId, fileId)
        dao.insertAuthor("Amamori Takibi")
        dao.linkAuthor(seriesId, "Amamori Takibi")

        val series = repository.shelf.first().single()

        assertEquals(listOf("Amamori Takibi"), series.authors)
        val volume = series.volumes.single()
        assertEquals(fileId, volume.currentFile?.fileId)
        assertEquals(Instant.fromEpochSeconds(1), volume.addedAt)
    }

    @Test
    fun `marcar una serie como favorita se ve en el estante`() = runBlocking {
        val seriesId = dao.insert(seriesRow())
        dao.insert(volumeRow(seriesId, 1.0))
        assertEquals(false, repository.shelf.first().single().isFavorite)

        repository.setFavorite(seriesId, true)
        assertEquals(true, repository.shelf.first().single().isFavorite)

        repository.setFavorite(seriesId, false)
        assertEquals(false, repository.shelf.first().single().isFavorite)
    }

    @Test
    fun `se sabe en que carpeta estaba un archivo`() = runBlocking {
        val folderId =
            database.watchedFolderDao().insert(
                WatchedFolderEntity(
                    treeUri = "content://carpeta",
                    displayName = "Novelas",
                    addedAt = Instant.fromEpochSeconds(1)
                )
            )
        val inFolder =
            fileRow("content://1").copy(folderId = folderId, relativePath = "Serie/libro.epub")
        val inFolderId = database.bookFileDao().insert(inFolder)
        val looseId = database.bookFileDao().insert(fileRow("content://2"))

        assertEquals(
            FileLocation("libro.epub", "Novelas", "Serie/libro.epub"),
            repository.fileLocation(inFolderId)
        )
        assertNull(repository.fileLocation(looseId)?.folderName)
        assertNull(repository.fileLocation(99))
    }

    @Test
    fun `una direccion anterior muestra su serie`() = runBlocking {
        val seriesId = dao.insert(seriesRow("Serie A"))
        val volume = volumeRow(seriesId, 2.0).copy(spineColor = 1, accentColor = 2)
        val volumeId = dao.insert(volume)
        val files = database.bookFileDao()
        val fileId = files.insert(fileRow(volumeId = volumeId))
        val file = checkNotNull(files.byId(fileId))
        files.move(file, "content://nueva")

        val expected = BookLabel("Serie A", 2.0, volumeId, spineColor = 1, accentColor = 2)
        assertEquals(expected, repository.bookLabel(file.documentUri))
        assertEquals(expected, repository.bookLabel("content://nueva"))
    }

    @Test
    fun `un archivo suelto muestra su titulo`() = runBlocking {
        val files = database.bookFileDao()
        val titled = fileRow().copy(documentUri = "content://a", embeddedTitle = "Un título")
        files.insert(titled)
        files.insert(
            titled.copy(
                documentUri = "content://b",
                fileName = "sin titulo.epub",
                embeddedTitle = null
            )
        )

        // El lector guarda así un EPUB que no trae título.
        files.insert(
            titled.copy(documentUri = "content://c", fileName = "vacio.epub", embeddedTitle = "")
        )

        assertEquals(BookLabel("Un título", null), repository.bookLabel("content://a"))
        assertEquals(BookLabel("sin titulo", null), repository.bookLabel("content://b"))
        assertEquals(BookLabel("vacio", null), repository.bookLabel("content://c"))
        assertNull(repository.bookLabel("content://desconocido"))
    }

    @Test
    fun `el libro se encuentra por su direccion actual y por una anterior`() = runBlocking {
        val seriesId = dao.insert(seriesRow("Serie A"))
        dao.insert(volumeRow(seriesId, 1.0))
        val volumeId = dao.insert(volumeRow(seriesId, 2.0))
        val files = database.bookFileDao()
        val fileId = files.insert(fileRow("content://vieja", volumeId))
        files.move(checkNotNull(files.byId(fileId)), "content://nueva")

        for (uri in listOf("content://nueva", "content://vieja")) {
            val book = repository.observeBook(uri).first()
            assertEquals("Serie A", book?.series?.title)
            assertEquals(2, book?.series?.volumes?.size)
            assertEquals(volumeId, book?.volume?.id)
        }
    }

    @Test
    fun `un archivo que no esta en ninguna serie no tiene tomo`() = runBlocking {
        database.bookFileDao().insert(fileRow("content://suelto"))

        assertNull(repository.observeBook("content://suelto").first())
        assertNull(repository.observeBook("content://desconocido").first())
    }

    @Test
    fun `el libro avisa si cambian los colores de su portada`() = runBlocking {
        val volumeId = dao.insert(volumeRow(dao.insert(seriesRow()), 1.0))
        database.bookFileDao().insert(fileRow("content://libro", volumeId))
        val book = repository.observeBook("content://libro")
        assertNull(book.first()?.volume?.spineColor)

        val colored = async { book.first { it?.volume?.spineColor != null } }
        dao.saveSpineColor(volumeId, coverPath = null, color = 0xB8436A, accent = 0xF4B942)

        val volume = withTimeout(5.seconds) { colored.await() }?.volume
        assertEquals(0xB8436A, volume?.spineColor)
        assertEquals(0xF4B942, volume?.accentColor)
    }
}
