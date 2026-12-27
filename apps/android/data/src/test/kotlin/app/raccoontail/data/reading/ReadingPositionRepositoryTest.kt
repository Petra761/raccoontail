package app.raccoontail.data.reading

import android.content.ContentProvider
import android.content.ContentValues
import android.database.Cursor
import android.database.MatrixCursor
import android.net.Uri
import android.provider.DocumentsContract.Document
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.progressRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.mediatype.MediaType
import org.robolectric.Robolectric
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val BOOK_1 = "content://libros/tomo%201.epub"
private const val BOOK_2 = "content://libros/tomo%202.epub"

@RunWith(RobolectricTestRunner::class)
class ReadingPositionRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val legacyStorage = testLegacyStorage(context)
    private val clock = TickingClock()
    private val repository = newRepository()

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `un libro nunca abierto no tiene posicion`() = runBlocking {
        assertNull(repository.position(BOOK_1))
        assertNull(repository.returnPosition(BOOK_1))
        assertNull(repository.lastBook.first())
    }

    @Test
    fun `cada libro conserva su propia posicion`() = runBlocking {
        repository.savePosition(BOOK_1, page(0.1))
        repository.savePosition(BOOK_2, page(0.2))
        repository.savePosition(BOOK_1, page(0.3))

        assertEquals(page(0.3), repository.position(BOOK_1))
        assertEquals(page(0.2), repository.position(BOOK_2))
    }

    @Test
    fun `lo que la voz guarda tarde no revive un libro quitado`() = runBlocking {
        val fileId =
            database.bookFileDao().insert(
                fileRow(BOOK_1).copy(ignoredReason = IgnoreReason.REMOVED_FROM_LIBRARY)
            )

        repository.saveVoicePosition(BOOK_1, page(0.3))
        assertNull(database.readingProgressDao().byFile(fileId))

        // Abierto otra vez en el lector sí recuerda su página, y desde ahí también con la voz.
        repository.savePosition(BOOK_1, page(0.1))
        repository.saveVoicePosition(BOOK_1, page(0.4))
        assertEquals(page(0.4), repository.position(BOOK_1))
    }

    @Test
    fun `la voz guarda por donde va un libro que nunca se abrio`() = runBlocking {
        repository.saveVoicePosition(BOOK_1, page(0.3))

        assertEquals(page(0.3), repository.position(BOOK_1))
    }

    @Test
    fun `el ultimo libro es el leido mas recientemente`() = runBlocking {
        repository.saveBookDetails(BOOK_1, "Tomo 1")
        repository.savePosition(BOOK_1, page(0.1))
        repository.savePosition(BOOK_2, page(0.1))
        // Sin título dentro del libro, se ve el nombre del archivo.
        assertEquals(LastBook(BOOK_2, "tomo 2.epub"), repository.lastBook.first())

        repository.savePosition(BOOK_1, page(0.2))

        assertEquals(LastBook(BOOK_1, "Tomo 1"), repository.lastBook.first())
    }

    @Test
    fun `la pagina para volver se guarda aparte y se puede borrar`() = runBlocking {
        repository.savePosition(BOOK_1, page(0.9))
        repository.saveReturnPosition(BOOK_1, page(0.1))

        assertEquals(page(0.9), repository.position(BOOK_1))
        assertEquals(page(0.1), repository.returnPosition(BOOK_1))

        // Pasar página no la borra.
        repository.savePosition(BOOK_1, page(0.95))
        assertEquals(page(0.1), repository.returnPosition(BOOK_1))

        repository.saveReturnPosition(BOOK_1, null)

        assertNull(repository.returnPosition(BOOK_1))
        assertEquals(page(0.95), repository.position(BOOK_1))
    }

    @Test
    fun `un archivo que ya no existe conserva su posicion`() = runBlocking {
        // Nada responde a esta dirección: Android no da nombre, tamaño ni fecha.
        repository.savePosition(BOOK_1, page(0.4))

        assertEquals(page(0.4), repository.position(BOOK_1))
        val file = checkNotNull(database.bookFileDao().byUri(BOOK_1))
        assertEquals("tomo 1.epub", file.fileName)
        assertEquals(0L, file.sizeBytes)
        assertNull(file.folderId)
        assertNull(file.fingerprint)
    }

    @Test
    fun `guardar y leer posiciones no espera a la app de archivos`() = runBlocking {
        val provider = Robolectric.setupContentProvider(FilesApp::class.java, "libros")
        saveAsVersion010()

        repository.savePosition(BOOK_1, page(0.6))
        repository.position(BOOK_2)

        // Una app de archivos lenta dejaría esperando a todos los libros.
        assertEquals(0, provider.queries)
    }

    @Test
    fun `al abrir un libro se guarda lo que Android sabe del archivo`() = runBlocking {
        Robolectric.setupContentProvider(FilesApp::class.java, "libros")
        repository.savePosition(BOOK_1, page(0.6))

        repository.saveBookDetails(BOOK_1, "Tomo 1")

        val file = checkNotNull(database.bookFileDao().byUri(BOOK_1))
        assertEquals("Tomo 1", file.embeddedTitle)
        assertEquals("m4k3ine001.epub", file.fileName)
        assertEquals("m4k3ine001.epub", file.relativePath)
        assertEquals(2_048L, file.sizeBytes)
        assertEquals(Instant.fromEpochMilliseconds(5_000), file.lastModifiedAt)
    }

    @Test
    fun `dos guardados a la vez crean un solo archivo`() = runBlocking {
        val saves =
            List(20) { index ->
                launch(Dispatchers.Default) {
                    repository.savePosition(BOOK_1, page(index / 20.0))
                }
            }
        saves.forEach { it.join() }

        // La dirección es única: un segundo archivo habría hecho fallar la prueba.
        assertNotNull(repository.position(BOOK_1))
    }

    @Test
    fun `una posicion ilegible se ignora`() = runBlocking {
        val fileId = database.bookFileDao().insert(fileRow(BOOK_1))
        database.readingProgressDao().save(
            progressRow(fileId, clock.now()).copy(locatorJson = "no es JSON")
        )

        assertNull(repository.position(BOOK_1))
    }

    @Test
    fun `una posicion sin avance total conserva el ultimo conocido`() = runBlocking {
        repository.savePosition(BOOK_1, page(0.4))
        repository.savePosition(BOOK_1, page(total = null))

        assertEquals(page(total = null), repository.position(BOOK_1))
        assertEquals(0.4, savedProgress(BOOK_1)?.progression)
    }

    @Test
    fun `leer un archivo con tomo lo marca como el ultimo leido`() = runBlocking {
        val seriesId = database.seriesDao().insert(seriesRow())
        val volumeId = database.seriesDao().insert(volumeRow(seriesId, 1.0))
        val fileId = database.bookFileDao().insert(fileRow(BOOK_1, volumeId))

        repository.savePosition(BOOK_1, page(0.1))

        assertEquals(fileId, database.seriesDao().volume(volumeId)?.lastReadFileId)
    }

    @Test
    fun `lo guardado por la version anterior se copia una sola vez`() = runBlocking {
        saveAsVersion010()

        assertEquals(page(0.5), repository.position(BOOK_1))
        assertEquals(page(0.1), repository.returnPosition(BOOK_1))
        assertEquals(page(0.7), repository.position(BOOK_2))
        assertEquals(0.7, savedProgress(BOOK_2)?.progression)
        assertEquals(LastBook(BOOK_1, "Tomo 1"), repository.lastBook.first())
        assertEquals(0, legacyStorage.data.first().asMap().size)
    }

    @Test
    fun `el ultimo libro de la version anterior aparece sin abrir nada`() = runBlocking {
        saveAsVersion010()

        assertEquals(LastBook(BOOK_1, "Tomo 1"), repository.lastBook.first())
    }

    @Test
    fun `repetir la copia no pisa lo leido despues`() = runBlocking {
        repository.savePosition(BOOK_1, page(0.9))
        // Como si la app se hubiera cerrado antes de vaciar el almacenamiento anterior.
        saveAsVersion010()

        val reopened = newRepository()

        assertEquals(page(0.9), reopened.position(BOOK_1))
        assertEquals(page(0.7), reopened.position(BOOK_2))
    }

    private fun newRepository() = testReadingPositions(context, database, legacyStorage, clock)

    /** Deja los datos tal como los guardaba la versión 0.1.0. */
    private suspend fun saveAsVersion010() {
        legacyStorage.edit { preferences ->
            preferences[stringPreferencesKey("position:$BOOK_1")] = page(0.5).toJSON().toString()
            preferences[stringPreferencesKey("return_position:$BOOK_1")] =
                page(0.1).toJSON().toString()
            preferences[stringPreferencesKey("position:$BOOK_2")] = page(0.7).toJSON().toString()
            preferences[stringPreferencesKey("last_book_uri")] = BOOK_1
            preferences[stringPreferencesKey("last_book_title")] = "Tomo 1"
        }
    }

    @Test
    fun `un libro que se mudo guarda su posicion en el mismo archivo`() = runBlocking {
        val fileId = insertMoved(from = BOOK_1, to = BOOK_2)

        // El lector que ya estaba abierto solo conoce la dirección anterior.
        repository.savePosition(BOOK_1, page(0.7))

        assertEquals(page(0.7), repository.position(BOOK_2))
        assertEquals(0.7, database.readingProgressDao().byFile(fileId)?.progression)
    }

    @Test
    fun `la direccion actual manda sobre la anterior`() = runBlocking {
        insertMoved(from = BOOK_1, to = BOOK_2)
        // Otro libro ocupa ahora la dirección que dejó el primero.
        database.bookFileDao().insert(fileRow(BOOK_1))

        repository.savePosition(BOOK_1, page(0.1))
        repository.savePosition(BOOK_2, page(0.2))

        assertEquals(page(0.1), repository.position(BOOK_1))
        assertEquals(page(0.2), repository.position(BOOK_2))
    }

    private suspend fun insertMoved(from: String, to: String): Long {
        val fileId = database.bookFileDao().insert(fileRow(from))
        database.bookFileDao().move(fileRow(from).copy(id = fileId), newUri = to)
        return fileId
    }

    private suspend fun savedProgress(bookUri: String) =
        database.bookFileDao().byUri(bookUri)?.let { database.readingProgressDao().byFile(it.id) }

    private fun page(total: Double?) = Locator(
        href = Url("cap1.xhtml")!!,
        mediaType = MediaType.XHTML,
        locations = Locator.Locations(progression = 0.5, totalProgression = total)
    )
}

/** App de archivos de prueba: responde siempre lo mismo y cuenta las consultas. */
class FilesApp : ContentProvider() {
    var queries = 0

    override fun query(
        uri: Uri,
        projection: Array<String>?,
        selection: String?,
        selectionArgs: Array<String>?,
        sortOrder: String?
    ): Cursor {
        queries++
        return MatrixCursor(
            arrayOf(
                Document.COLUMN_DISPLAY_NAME,
                Document.COLUMN_SIZE,
                Document.COLUMN_LAST_MODIFIED
            )
        ).apply { addRow(arrayOf<Any>("m4k3ine001.epub", 2_048L, 5_000L)) }
    }

    override fun onCreate() = true

    override fun getType(uri: Uri): String? = null

    override fun insert(uri: Uri, values: ContentValues?): Uri? = null

    override fun delete(uri: Uri, selection: String?, args: Array<String>?) = 0

    override fun update(
        uri: Uri,
        values: ContentValues?,
        selection: String?,
        args: Array<String>?
    ) = 0
}

/** Reloj de prueba: avanza un segundo cada vez que se consulta. */
private class TickingClock : Clock {
    private var now = Instant.fromEpochSeconds(1_000)

    @Synchronized
    override fun now(): Instant {
        now += 1.seconds
        return now
    }
}
