package app.raccoontail.volume

import android.graphics.Bitmap
import android.net.Uri
import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.RelinkResult
import app.raccoontail.data.review.testRelinks
import app.raccoontail.data.series.CoverRepository
import app.raccoontail.data.series.FileLocation
import app.raccoontail.data.series.IncompleteCoverRepository
import app.raccoontail.data.series.RemoveSeriesRepository
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.importing.CoverDownloads
import app.raccoontail.importing.FullCovers
import app.raccoontail.player.FakeVoiceControl
import app.raccoontail.reader.VoiceState
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.IOException
import kotlin.coroutines.ContinuationInterceptor
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

private val DAY_ONE = Instant.fromEpochSeconds(1)

@OptIn(ExperimentalCoroutinesApi::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class VolumeActionsViewModelTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val repository = SeriesRepository(database)
    private val coverFiles = CoverFiles(context)
    private val catalog = CatalogRepository(database, coverFiles, Clock.System)

    /** Lo que contesta el servidor de portadas: una imagen, o `null` si no hay conexión. */
    private var catalogCover: ByteArray? = null
    private val server =
        MockEngine { respond(catalogCover ?: throw IOException("Sin conexión")) }
    private val voice = FakeVoiceControl()
    private val downloads = CoverDownloads(HttpClient(server), catalog)
    private val viewModel =
        VolumeActionsViewModel(
            repository,
            ReadingStatusRepository(database, Clock.System),
            CoverRepository(database, coverFiles, Clock.System),
            downloads,
            RemoveSeriesRepository(database, coverFiles, Clock.System),
            testRelinks(context, database),
            FullCovers(
                IncompleteCoverRepository(database, coverFiles, catalog),
                BookDetailsReader(BookOpener(context)),
                downloads
            ),
            voice
        )

    @Test
    fun `tocar un tomo con varios archivos pregunta cual la primera vez`() = actionsTest {
        val series = addSeries(listOf("en", "es"))

        viewModel.open(series.volumes.first())

        val dialog = viewModel.dialog.value as VolumeDialog.ChooseFile
        assertEquals(listOf("en", "es"), dialog.files.map { it.language })
        assertEquals("es", dialog.suggested.language)
        assertNull(viewModel.bookToOpen.value)

        viewModel.read(dialog.suggested)

        assertEquals("content://1-es", viewModel.bookToOpen.value)
        assertNull(viewModel.dialog.value)
    }

    @Test
    fun `despues abre el ultimo leido`() = actionsTest {
        val volume = addSeries(listOf("en", "es")).volumes.first()
        val english = volume.files.first { it.language == "en" }
        database.seriesDao().updateLastReadFile(volume.id, english.fileId)
        val series = shelfSeries()

        viewModel.open(series.volumes.first())

        assertEquals("content://1-en", viewModel.bookToOpen.value)
        assertNull(viewModel.dialog.value)
    }

    @Test
    fun `tocar un tomo sin archivo explica que falta`() = actionsTest {
        val fileId = addSeries(listOf("es")).volumes.first().files.first().fileId
        database.bookFileDao().markMissing(fileId, DAY_ONE)
        val series = shelfSeries()

        viewModel.open(series.volumes.first())

        val dialog = viewModel.dialog.filterIsInstance<VolumeDialog.Missing>().soon()
        assertEquals(FileLocation("es.epub", null, "es.epub"), dialog.location)
        assertNull(viewModel.bookToOpen.value)
    }

    @Test
    fun `otro archivo para un tomo sin el suyo se pregunta y despues se abre`() = actionsTest {
        val volume = addSeries(listOf("es")).volumes.first()
        database.bookFileDao().markMissing(volume.files.first().fileId, DAY_ONE)
        val book = File.createTempFile("nuevo", ".epub").also { writeTestEpub(it) }
        val uri = Uri.fromFile(book).toString()

        viewModel.relink(volume.id, uri)

        val dialog = viewModel.dialog.filterIsInstance<VolumeDialog.OtherFile>().soon()
        assertEquals(RelinkResult.OtherFile(uri, book.name, null, 0), dialog.file)
        assertNull(viewModel.bookToOpen.value)

        viewModel.useOtherFile(volume.id, uri)

        assertEquals(uri, viewModel.bookToOpen.filterNotNull().soon())
        assertNull(viewModel.dialog.value)
    }

    @Test
    fun `lo que no es un libro no se enlaza y se avisa`() = actionsTest {
        val volume = addSeries(listOf("es")).volumes.first()
        database.bookFileDao().markMissing(volume.files.first().fileId, DAY_ONE)
        val photo = File.createTempFile("foto", ".epub").apply { writeText("no soy un libro") }

        viewModel.relink(volume.id, Uri.fromFile(photo).toString())

        assertEquals(VolumeMessage.NotABook, viewModel.message.filterNotNull().soon())
        assertNull(viewModel.bookToOpen.value)
    }

    @Test
    fun `cambiar un estado se puede deshacer`() = actionsTest {
        val series = addSeries(listOf("es"))
        val volume = series.volumes.first()
        viewModel.showMenu(series, volume, fromShelf = true)

        viewModel.setStatus(series, volume, ReadingStatus.FINISHED)

        // El aviso queda detrás de la hoja: se cierra para que se vea.
        assertNull(viewModel.dialog.value)
        val message = viewModel.message.filterNotNull().soon()
        assertEquals(ReadingStatus.FINISHED, shelfSeries().volumes.first().status)

        viewModel.undo(message)

        withTimeout(5.seconds) {
            repository.shelf.first {
                it.single().volumes.first().status == ReadingStatus.PENDING
            }
        }
    }

    @Test
    fun `terminar la serie avisa de cuantos tomos cambiaron`() = actionsTest {
        val series = addSeries(listOf("es"), listOf("es"), listOf("es"))
        val volume = series.volumes.first()
        ReadingStatusRepository(database, Clock.System).setStatus(volume.id, ReadingStatus.FINISHED)

        viewModel.finishSeries(series.id)

        val message = viewModel.message.filterIsInstance<VolumeMessage.SeveralFinished>().soon()
        assertEquals(2, message.change.count)
    }

    @Test
    fun `cambiar la portada cierra la hoja y se puede deshacer`() = actionsTest {
        val series = addSeries(listOf("es"))
        val volume = series.volumes.first()
        viewModel.changeCover(series, volume)
        coverDialog { true }

        viewModel.chooseCover(volume.id, "/b.jpg", CoverSource.FILE)

        assertNull(viewModel.dialog.value)
        val message = viewModel.message.filterIsInstance<VolumeMessage.CoverChanged>().soon()
        assertEquals("/b.jpg", shelfSeries().volumes.first().coverPath)

        viewModel.undo(message)

        withTimeout(5.seconds) {
            repository.shelf.first { it.single().volumes.first().coverPath == null }
        }
    }

    @Test
    fun `poner una imagen del celular avisa de si se pudo`() = actionsTest {
        val series = addSeries(listOf("es"))
        val volume = series.volumes.first()
        val image = File.createTempFile("foto", ".jpg").apply { writeBytes(jpeg()) }

        viewModel.chooseImage(volume.id, "content://no/existe")
        val failed = viewModel.message.filterNotNull().soon()
        assertEquals(VolumeMessage.ImageNotOpened, failed)
        viewModel.onMessageShown(failed)

        viewModel.chooseImage(volume.id, Uri.fromFile(image).toString())
        viewModel.message.filterIsInstance<VolumeMessage.CoverChanged>().soon()
        assertNotNull(shelfSeries().volumes.first().coverPath)
    }

    @Test
    fun `la portada del catalogo que falta se descarga al abrir la hoja`() = actionsTest {
        catalogCover = jpeg()
        val series = addIdentifiedSeries()

        viewModel.changeCover(series, series.volumes.first())

        assertTrue(coverDialog { true }.isDownloading)
        val dialog = coverDialog { !it.isDownloading }
        assertNotNull(dialog.options.catalog?.coverPath)
        // Al tomo le faltaba portada: la recibe, y así sale marcada.
        assertEquals(dialog.options.catalog?.coverPath, dialog.options.current)
    }

    @Test
    fun `sin conexion lo dice y deja elegir las demas`() = actionsTest {
        val series = addIdentifiedSeries()

        viewModel.changeCover(series, series.volumes.first())

        val dialog = coverDialog { !it.isDownloading }
        assertTrue(dialog.catalogFailed)
        assertNull(dialog.options.catalog?.coverPath)
    }

    private suspend fun coverDialog(condition: (VolumeDialog.Cover) -> Boolean) =
        withTimeout(5.seconds) {
            viewModel.dialog.filterIsInstance<VolumeDialog.Cover>().first(condition)
        }

    /** Una serie de la que se sabe la obra, pero sin su portada. */
    private suspend fun addIdentifiedSeries(): ShelfSeries {
        val seriesId = addSeries(listOf("es")).id
        val work = catalog.save(listOf(MAKEINE)).single()
        database.seriesDao().update(
            SeriesEntity(
                id = seriesId,
                kind = SeriesKind.LIGHT_NOVEL,
                primaryTitle = "Serie",
                catalogEntryId = work.id,
                createdAt = DAY_ONE
            )
        )
        return shelfSeries()
    }

    private fun jpeg(): ByteArray = ByteArrayOutputStream()
        .also {
            Bitmap
                .createBitmap(60, 90, Bitmap.Config.ARGB_8888)
                .compress(Bitmap.CompressFormat.JPEG, 90, it)
        }.toByteArray()

    @Test
    fun `quitar una serie avisa y vuelve al estante`() = actionsTest {
        val series = addSeries(listOf("es"))
        voice.state.value = VoiceState(bookUri = "content://otro", playing = true)
        var isRemoved = false

        viewModel.removeSeries(series) { isRemoved = true }

        assertEquals(VolumeMessage.SeriesRemoved, viewModel.message.filterNotNull().soon())
        assertTrue(isRemoved)
        assertTrue(repository.shelf.first().isEmpty())
        // La voz leía otro libro.
        assertEquals(0, voice.stops)
    }

    @Test
    fun `si la voz lee esa serie se detiene antes`() = actionsTest {
        val series = addSeries(listOf("es"))
        voice.state.value = VoiceState(bookUri = "content://1-es", playing = true)

        viewModel.removeSeries(series) {}

        assertEquals(VolumeMessage.SeriesRemoved, viewModel.message.filterNotNull().soon())
        assertEquals(1, voice.stops)
    }

    @Test
    fun `una voz que no contesta no impide quitarla`() = actionsTest {
        val series = addSeries(listOf("es"))
        voice.state.value = VoiceState(bookUri = "content://1-es", playing = true)
        voice.stopsWhenAsked = false

        viewModel.removeSeries(series) {}

        assertEquals(VolumeMessage.SeriesRemoved, viewModel.message.filterNotNull().soon())
    }

    @Test
    fun `si no se pudo quitar lo dice y se queda en la ficha`() = actionsTest {
        val series = addSeries(listOf("es"))
        database.openHelper.writableDatabase.execSQL(
            "CREATE TRIGGER fallo BEFORE DELETE ON series BEGIN SELECT RAISE(ABORT, 'fallo'); END"
        )
        var isRemoved = false

        viewModel.removeSeries(series) { isRemoved = true }

        assertEquals(VolumeMessage.SeriesNotRemoved, viewModel.message.filterNotNull().soon())
        assertFalse(isRemoved)
        assertEquals(1, repository.shelf.first().size)
    }

    /** Pone en el estante una serie. Cada lista son los idiomas de los archivos de un tomo. */
    private suspend fun addSeries(vararg volumes: List<String>): ShelfSeries {
        val seriesId =
            database.seriesDao().insert(
                SeriesEntity(
                    kind = SeriesKind.LIGHT_NOVEL,
                    primaryTitle = "Serie",
                    createdAt = DAY_ONE
                )
            )
        volumes.forEachIndexed { index, languages ->
            val number = index + 1
            val volumeId =
                database.seriesDao().insert(
                    VolumeEntity(
                        seriesId = seriesId,
                        number = number.toDouble(),
                        createdAt = DAY_ONE
                    )
                )
            for (language in languages) {
                database.bookFileDao().insert(
                    BookFileEntity(
                        volumeId = volumeId,
                        documentUri = "content://$number-$language",
                        relativePath = "$language.epub",
                        fileName = "$language.epub",
                        format = BookFormat.EPUB,
                        sizeBytes = 100,
                        lastModifiedAt = DAY_ONE,
                        language = language,
                        addedAt = DAY_ONE
                    )
                )
            }
        }
        return shelfSeries()
    }

    private suspend fun shelfSeries(): ShelfSeries = repository.shelf.first().single()

    private suspend fun <T> Flow<T>.soon(): T = withTimeout(5.seconds) { first() }

    /** El ViewModel trabaja en el hilo principal: en las pruebas, el de la propia prueba. */
    private fun actionsTest(test: suspend CoroutineScope.() -> Unit) = runBlocking {
        Dispatchers.setMain(coroutineContext[ContinuationInterceptor] as CoroutineDispatcher)
        try {
            test()
        } finally {
            Dispatchers.resetMain()
            database.close()
        }
    }
}
