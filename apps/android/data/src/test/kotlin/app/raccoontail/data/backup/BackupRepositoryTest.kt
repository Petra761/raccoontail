package app.raccoontail.data.backup

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.net.Uri
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.database.SeriesTitleEntity
import app.raccoontail.data.database.fileRow
import app.raccoontail.data.database.seriesRow
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.database.volumeRow
import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.TestReview
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.backup.Backup
import app.raccoontail.domain.backup.Library
import java.io.File
import java.util.zip.ZipFile
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

/** Un celular con libros y otro vacío. */
@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class BackupRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val oldDatabase = testDatabase(context)
    private val newDatabase = testDatabase(context)
    private val old = TestBackups(context, oldDatabase)
    private val new = TestBackups(context, newDatabase)
    private val zip by lazy { File(folder.root, "raccoontail.zip") }

    @After
    fun closeDatabases() {
        oldDatabase.close()
        newDatabase.close()
    }

    @Test
    fun `en un celular vacio queda la misma coleccion`() = runBlocking {
        fillOldPhone()

        val backup = moveToNewPhone()

        val before = old.library.read()
        val after = new.library.read()
        assertEquals(before.asText(), after.asText())
        assertEquals(1, after.series.size)
        assertEquals(before.volumes.size, backup.library.volumes.size)
    }

    @Test
    fun `recuerda cuando se hizo el ultimo y que llevaba`() = runBlocking {
        fillOldPhone()
        assertNull(old.repository.lastBackup.first())

        val backup = moveToNewPhone()

        val last = checkNotNull(old.repository.lastBackup.first())
        // Se guarda en milisegundos.
        assertEquals(backup.createdAt.toEpochMilliseconds(), last.at.toEpochMilliseconds())
        assertEquals(backup.library.volumes.size, last.volumeCount)
        assertEquals(backup.library.series.size, last.seriesCount)
    }

    @Test
    fun `los archivos recuperados constan como no encontrados`() = runBlocking {
        fillOldPhone()
        moveToNewPhone()

        val files = newDatabase.bookFileDao().allWithFingerprint()

        assertEquals(3, files.size)
        assertTrue(files.all { it.presence == FilePresence.MISSING && it.folderId == null })
    }

    @Test
    fun `al encontrar el archivo en una carpeta se enlaza con su progreso`() = runBlocking {
        fillOldPhone()
        moveToNewPhone()

        TestReview(newDatabase, context).find("novelas/uno.epub", fingerprint = "huella-1")

        val file = newDatabase.bookFileDao().allWithFingerprint().single {
            it.fingerprint ==
                "huella-1"
        }
        assertEquals(FilePresence.PRESENT, file.presence)
        assertEquals("content://arbol/novelas/uno.epub", file.documentUri)
        assertTrue(file.volumeId != null)
        assertEquals(0.38, newDatabase.readingProgressDao().all().single().progression, 0.0)
        assertEquals(3, newDatabase.bookFileDao().allWithFingerprint().size)
    }

    @Test
    fun `sumar dos veces el mismo no cambia nada`() = runBlocking {
        fillOldPhone()
        val backup = moveToNewPhone()
        val once = new.library.read()

        assertTrue(new.repository.summarize(backup).changesNothing)
        new.repository.add(backup, withSettings = false)

        assertEquals(once, new.library.read())
    }

    @Test
    fun `un libro que esperaba en la revision entra en su tomo`() = runBlocking {
        fillOldPhone()
        val fileId =
            TestReview(newDatabase, context).import("novelas/uno.epub", fingerprint = "huella-1")

        moveToNewPhone()

        val file = checkNotNull(newDatabase.bookFileDao().byId(fileId))
        assertTrue(file.volumeId != null)
        assertEquals(FilePresence.PRESENT, file.presence)
        assertEquals(ReviewStatus.APPROVED, newDatabase.reviewDao().byFile(fileId)?.status)
    }

    @Test
    fun `lo que ya habia se conserva y gana el progreso mas reciente`() = runBlocking {
        fillOldPhone()
        val dao = newDatabase.seriesDao()
        val seriesId = dao.insert(seriesRow(MAKEINE.titles.first().text))
        val volumeId = dao.insert(volumeRow(seriesId, 1.0))
        val fileId =
            newDatabase.bookFileDao().insert(
                fileRow("content://aqui", volumeId).copy(fingerprint = "huella-1")
            )
        newDatabase.readingProgressDao().save(progress(fileId, 0.9, readAt = 1))
        dao.insert(volumeRow(seriesId, 7.0))

        moveToNewPhone()

        val series = new.library.read().series.single()
        assertEquals(seriesId, series.localId)
        assertEquals(listOf(1.0, 2.0, 7.0), series.volumes.map { it.number }.sortedBy { it })
        assertEquals(0.38, newDatabase.readingProgressDao().all().single().progression, 0.0)
        assertEquals("content://aqui", newDatabase.bookFileDao().byId(fileId)?.documentUri)
    }

    @Test
    fun `la portada elegida va completa y la de la app reducida`() = runBlocking {
        fillOldPhone()
        moveToNewPhone()

        val covers = new.library.read().volumes.associate { it.number to checkNotNull(it.cover) }

        val fromFile = covers.getValue(1.0)
        assertEquals(CoverSource.FILE, fromFile.source)
        assertEquals(240, widthOf(fromFile.path))
        val chosen = covers.getValue(2.0)
        assertEquals(CoverSource.USER, chosen.source)
        assertEquals(600, widthOf(chosen.path))
        assertEquals(listOf(1.0), newDatabase.seriesDao().withIncompleteCover().map { it.number })
    }

    @Test
    fun `la portada que no cabia en el respaldo se sigue esperando`() = runBlocking {
        fillOldPhone()
        zip.outputStream().let { old.archive.write(old.repository.current(), it, 0) }
        val backup = (new.repository.read(uri(zip)) as BackupReadResult.Read).backup

        new.repository.add(backup, withSettings = false)

        val waiting = newDatabase.seriesDao().withIncompleteCover()
        assertEquals(listOf(1.0, 2.0), waiting.map { it.number }.sortedBy { it })
        assertTrue(waiting.all { it.coverPath == null && it.coverSource == CoverSource.FILE })
        assertTrue(new.repository.summarize(backup).changesNothing)

        // Uno que sí trae las imágenes las pone, y el que no las trae no las quita.
        moveToNewPhone()
        assertEquals(600, widthOf(coverPath(2.0)))
        new.repository.add(backup, withSettings = false)
        assertEquals(600, widthOf(coverPath(2.0)))
    }

    @Test
    fun `la portada del catalogo cambia la miniatura pero no la elegida`() = runBlocking {
        val seriesId = fillOldPhone()
        val volume = oldDatabase.seriesDao().volume(seriesId, 1.0)
        oldDatabase.seriesDao().update(checkNotNull(volume).copy(coverSource = CoverSource.CATALOG))
        moveToNewPhone()
        val series = newDatabase.seriesDao().shelf().single()
        val chosen = new.library.read().volumes.single { it.number == 2.0 }.cover

        CatalogRepository(newDatabase, CoverFiles(context), Clock.System)
            .saveCover(checkNotNull(series.series.catalogEntryId), image(300))

        val covers = new.library.read().volumes.associate { it.number to it.cover }
        assertEquals(300, widthOf(covers[1.0]?.path))
        assertEquals(chosen, covers[2.0])
    }

    @Test
    fun `los ajustes se ponen solo si se piden`() = runBlocking {
        old.reader.update { it.copy(font = ReaderFont.SERIF, background = PageBackground.TINTA) }
        old.voice.saveSpeed(1.5f)
        old.shelf.setShowSpines(false)
        val backup = old.repository.current()

        new.repository.add(backup, withSettings = false)
        assertEquals(1f, new.voice.speed())

        new.repository.add(backup, withSettings = true)
        assertEquals(old.reader.settings.first(), new.reader.settings.first())
        assertEquals(1.5f, new.voice.speed())
        assertFalse(new.shelf.settings.first().showSpines)
    }

    @Test
    fun `el respaldo no lleva carpetas ni direcciones`() = runBlocking {
        fillOldPhone()
        old.repository.saveTo(uri(zip))

        val text =
            ZipFile(zip).use { zip ->
                zip.getInputStream(zip.getEntry("respaldo.json")).reader().readText()
            }

        assertFalse("content://" in text)
        assertFalse(context.filesDir.path in text)
        assertFalse("localId" in text)
    }

    @Test
    fun `si no se puede escribir se dice y no cuenta como respaldo`() = runBlocking {
        assertFalse(old.repository.saveTo("content://no-existe/archivo"))
        assertNull(old.repository.lastBackup.first())
    }

    /** Guarda un respaldo del celular viejo en un archivo y lo suma en el nuevo. */
    private suspend fun moveToNewPhone(): Backup {
        assertTrue(old.repository.saveTo(uri(zip)))
        val result = new.repository.read(uri(zip)) as BackupReadResult.Read
        new.repository.add(result.backup, withSettings = false)
        return result.backup
    }

    /** Una serie identificada con dos tomos, y un archivo ignorado. */
    private suspend fun fillOldPhone(): Long {
        val dao = oldDatabase.seriesDao()
        val files = oldDatabase.bookFileDao()
        val covers = CoverFiles(context)
        val work =
            CatalogRepository(oldDatabase, covers, Clock.System).save(listOf(MAKEINE)).single()
        val seriesId =
            dao.insert(
                seriesRow(MAKEINE.titles.first().text)
                    .copy(catalogEntryId = work.id, isFavorite = true)
            )
        dao.insertTitles(
            listOf(
                SeriesTitleEntity(
                    seriesId = seriesId,
                    title = "Makeine",
                    titleType = TitleType.OTHER
                )
            )
        )
        dao.insertAuthor("Takibi Amamori")
        dao.linkAuthor(seriesId, "Takibi Amamori")

        val first =
            dao.insert(
                volumeRow(seriesId, 1.0, ReadingStatus.READING).copy(
                    statusSetManually = true,
                    statusChangedAt = Instant.fromEpochSeconds(50),
                    coverPath = covers.save(bitmap(600), "portada-1"),
                    coverSource = CoverSource.FILE
                )
            )
        val fileId =
            files.insert(
                fileRow("content://uno", first).copy(fingerprint = "huella-1", language = "es")
            )
        dao.updateLastReadFile(first, fileId)
        oldDatabase.readingProgressDao().save(progress(fileId, 0.38, readAt = 100))
        oldDatabase.bookmarkDao().insert(
            BookmarkEntity(
                fileId = fileId,
                locatorJson = """{"href":"cap1.xhtml","locations":{"progression":0.2}}""",
                label = "Una frase",
                createdAt = Instant.fromEpochSeconds(60)
            )
        )

        val second = dao.insert(volumeRow(seriesId, 2.0))
        files.insert(fileRow("content://dos", second).copy(fingerprint = "huella-2"))
        dao.update(
            checkNotNull(dao.volume(second)).copy(
                coverPath = covers.save(bitmap(600), "user_${second}_70000"),
                coverSource = CoverSource.USER
            )
        )

        files.insert(
            fileRow("content://tres").copy(
                fingerprint = "huella-3",
                ignoredReason = IgnoreReason.REMOVED_FROM_LIBRARY,
                ignoredAt = Instant.fromEpochSeconds(80)
            )
        )
        return seriesId
    }

    private fun progress(fileId: Long, progression: Double, readAt: Long) = ReadingProgressEntity(
        fileId = fileId,
        locatorJson = """{"href":"cap1.xhtml","locations":{"progression":$progression}}""",
        returnLocatorJson = """{"href":"cap2.xhtml"}""",
        progression = progression,
        activeReadingMs = 120_000,
        updatedAt = Instant.fromEpochSeconds(readAt)
    )

    /** Sin lo que solo vale en un celular: así se comparan dos. */
    private fun Library.asText() = old.archive.textOf(
        Backup(createdAt = Instant.fromEpochSeconds(0), library = this)
    )

    private suspend fun coverPath(number: Double) =
        new.library.read().volumes.single { it.number == number }.cover?.path

    private fun bitmap(width: Int) =
        Bitmap.createBitmap(width, width * 3 / 2, Bitmap.Config.ARGB_8888)

    private fun image(width: Int): ByteArray {
        val file = folder.newFile()
        file.outputStream().use { bitmap(width).compress(Bitmap.CompressFormat.JPEG, 90, it) }
        return file.readBytes()
    }

    private fun widthOf(path: String?) = BitmapFactory.decodeFile(path).width

    private fun uri(file: File) = Uri.fromFile(file).toString()
}
