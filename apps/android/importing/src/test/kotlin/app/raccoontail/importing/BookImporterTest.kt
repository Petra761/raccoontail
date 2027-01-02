package app.raccoontail.importing

import android.net.Uri
import androidx.work.NetworkType
import androidx.work.WorkInfo
import androidx.work.WorkManager
import androidx.work.testing.WorkManagerTestInitHelper
import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.volumeDetails
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.data.catalog.COTE_SECOND_YEAR
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.LookupRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.folders.FolderFilesRepository
import app.raccoontail.data.folders.FoundFile
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.ImportRepository
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.series.IncompleteCoverRepository
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.UnreadableReason
import java.io.File
import kotlin.time.Clock
import kotlin.time.Instant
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
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

@RunWith(RobolectricTestRunner::class)
class BookImporterTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val folderFiles = FolderFilesRepository(database, Clock.System)
    private val review = ReviewRepository(database, Clock.System)
    private val importer =
        BookImporter(
            ImportRepository(database, CoverFiles(context), Clock.System),
            BookDetailsReader(BookOpener(context)),
            FullCovers(
                IncompleteCoverRepository(
                    database,
                    CoverFiles(context),
                    CatalogRepository(database, CoverFiles(context), Clock.System)
                ),
                BookDetailsReader(BookOpener(context)),
                CoverDownloads(
                    FakeCovers(ByteArray(0)).client,
                    CatalogRepository(database, CoverFiles(context), Clock.System)
                )
            ),
            LookupScheduler(context)
        )
    private val folderId = runBlocking {
        WatchedFolderRepository(database, Clock.System).add("content://arbol", "Libros")
    }

    @Before
    fun startWorkManager() = WorkManagerTestInitHelper.initializeTestWorkManager(context)

    @After
    fun closeDatabase() = database.close()

    /** Los mismos datos y nombres que los cinco EPUB reales del usuario, en una carpeta. */
    @Test
    fun `los EPUB reales quedan en dos series con sus tomos en orden`() = runBlocking {
        val makeine = "Too Many Losing Heroines! [NL]"
        val cote = "COTE 2nd Year [LN]"
        epub("01 ¡Demasiadas Heroína Perdedoras!", "$makeine - Volumen 01 [Vlady]", makeine, "1")
        epub("Makiene-V02-Vlady", "Make Heroine ga Oosugiru! - Volumen 02 [Vlady]", makeine, "2")
        epub("Makeine - V05 [Vlady Pasos]", "Make Heroine - Volumen 05 [Vlady]", makeine, "5")
        epub("[CoA]Youzitsu Vol 15 EpubVersion by CrazyBerzerk", "$cote - Vol 04", cote, "4")
        epub("[CoA]Youzitsu Vol 15.5 EpubVersion by CrazyBerzerk", "$cote - Vol 04.5", cote, "4.5")

        importer.run()

        val groups = review.entries.first().map { it as ReviewEntry.SeriesGroup }
        assertEquals(
            listOf("COTE 2nd Year", "Too Many Losing Heroines!"),
            groups.map { it.title }
        )
        assertEquals(
            listOf(listOf(4.0, 4.5), listOf(1.0, 2.0, 5.0)),
            groups.map { group -> group.approvable.map { it.volumeNumber } }
        )
        assertNull(importer.progress.value)
    }

    /** Lo que contestó AniList de verdad: a una la encuentra y de la otra solo se acerca. */
    @Test
    fun `los EPUB reales quedan identificados`() = runBlocking {
        epub(
            "Makiene-V02-Vlady",
            "Make Heroine - Volumen 02",
            "Too Many Losing Heroines! [NL]",
            "2"
        )
        epub("[CoA]Youzitsu Vol 15", "COTE 2nd Year [LN] - Vol 04", "COTE 2nd Year [LN]", "4")
        importer.run()
        val catalog = CatalogRepository(database, CoverFiles(context), Clock.System)
        val answers =
            FakeCatalog(CatalogSource.ANILIST) { text ->
                if ("COTE" in text) listOf(COTE_SECOND_YEAR) else listOf(MAKEINE)
            }

        CatalogLookup(
            LookupRepository(database, catalog, Clock.System),
            listOf(answers),
            CoverDownloads(FakeCovers(ByteArray(0)).client, catalog)
        ).run()

        val (cote, makeine) = review.entries.first().map { it as ReviewEntry.SeriesGroup }
        assertEquals(1, cote.books.single().optionCount)
        assertEquals("Make Heroine ga Oosugiru!", makeine.title)
        assertEquals("Too Many Losing Heroines!", makeine.ready.single().secondTitle)
    }

    @Test
    fun `al importar se pide la consulta para cuando haya internet`() = runBlocking {
        epub("a", "Overlord Vol 1", "Overlord", "1")

        importer.run()

        val work =
            WorkManager.getInstance(context).getWorkInfosForUniqueWorkFlow(LOOKUP).first().single()
        assertEquals(WorkInfo.State.ENQUEUED, work.state)
        assertEquals(NetworkType.CONNECTED, work.constraints.requiredNetworkType)
    }

    @Test
    fun `un archivo roto no detiene a los demas`() = runBlocking {
        find(File(temporary.root, "a roto.epub").apply { writeText("a medio copiar") })
        epub("b", "Overlord Vol 1", "Overlord", "1")

        importer.run()

        val (good, bad) = review.pending.first().partition { it.unreadableReason == null }
        assertEquals("Overlord", good.single().title)
        assertEquals(UnreadableReason.DAMAGED, bad.single().unreadableReason)
    }

    @Test
    fun `lo que ahora no se puede leer se intenta en la siguiente busqueda`() = runBlocking {
        val file = epub("a", "Overlord Vol 1", "Overlord", "1")
        val content = file.readBytes()
        file.delete()

        importer.run()
        assertEquals(0, review.pending.first().size)

        file.writeBytes(content)
        importer.run()
        assertEquals(1, review.pending.first().size)
    }

    private suspend fun epub(name: String, title: String, series: String, volume: String): File {
        val file = File(temporary.root, "$name.epub")
        writeTestEpub(file, volumeDetails(title, series, volume))
        find(file)
        return file
    }

    /** Lo que hace la búsqueda de libros al encontrar el archivo. */
    private suspend fun find(file: File) = folderFiles.save(
        folderId,
        FoundFile(
            uri = Uri.fromFile(file).toString(),
            name = file.name,
            relativePath = "Makeine/${file.name}",
            sizeBytes = file.length(),
            modifiedAt = Instant.fromEpochMilliseconds(file.lastModified())
        ),
        fingerprint = file.name
    )
}
