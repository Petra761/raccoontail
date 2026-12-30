package app.raccoontail.data.catalog

import android.graphics.Bitmap
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.review.ApprovalRepository
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.ReviewRepository
import app.raccoontail.data.review.SameProgress
import app.raccoontail.data.review.TestReview
import app.raccoontail.data.review.approvable
import app.raccoontail.data.review.volume
import app.raccoontail.data.series.SeriesRepository
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.LookupResult
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.ScoredWork
import app.raccoontail.domain.ShelfSeries
import java.io.ByteArrayOutputStream
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.After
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

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class IdentifyRepositoryTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val covers = CoverFiles(context)
    private val catalog = CatalogRepository(database, covers, Clock.System)
    private val identify = IdentifyRepository(database, covers, Clock.System)
    private val lookups = LookupRepository(database, catalog, Clock.System)
    private val review = ReviewRepository(database, Clock.System)
    private val approvals =
        ApprovalRepository(database, SameProgress(BookOpener(context)), Clock.System)
    private val seriesRepository = SeriesRepository(database)
    private val test = TestReview(database, context)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `identificar un libro le pone la obra, el nombre elegido y el tomo`() = runBlocking {
        val id = test.import("x91k.epub")
        val saved = save(COTE_SECOND_YEAR.copy(authors = listOf("Kinugasa Shougo")))

        identify.identifyFiles(
            saved.id,
            "Classroom of the Elite: 2nd Year",
            mapOf(id to 4.0),
            CoverChoice.FILE
        )

        val book = review.pending.first().single()
        assertEquals("Classroom of the Elite: 2nd Year", book.title)
        assertEquals(COTE_SECOND_YEAR.mainTitle, book.secondTitle)
        assertEquals(4.0, book.volumeNumber)
        assertEquals("Kinugasa Shougo", book.author)
        assertEquals(saved.id, book.catalogEntryId)
        assertFalse(book.needsCheck)
        assertEquals(listOf(id), review.approvable())
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `identificar no toca un libro que ya se aprobo`() = runBlocking {
        val id = test.import("a.epub", volume("Overlord", 1.0))
        approveAll()
        val before = shelf()

        identify.identifyFiles(save(MAKEINE).id, "Makeine", mapOf(id to 7.0), CoverChoice.FILE)

        assertEquals(before, shelf())
        assertTrue(review.pending.first().isEmpty())
    }

    @Test
    fun `la portada es la que se elige y se puede volver a la del archivo`() = runBlocking {
        val id = test.import("a.epub", volume("Makeine", 1.0).copy(cover = image()))
        val own = checkNotNull(review.pending.first().single().coverPath)
        val saved = save(MAKEINE)
        val fromCatalog = catalog.saveCover(saved.id, jpeg())
        assertEquals(own, identify.fileCover(id))

        identify.identifyFiles(saved.id, "Makeine", mapOf(id to 1.0), CoverChoice.CATALOG)
        assertEquals(fromCatalog, review.pending.first().single().coverPath)

        identify.identifyFiles(saved.id, "Makeine", mapOf(id to 1.0), CoverChoice.FILE)
        assertEquals(own, review.pending.first().single().coverPath)
    }

    @Test
    fun `sin portada en el archivo se usa la del catalogo`() = runBlocking {
        val id = test.import("a.epub", volume("Makeine", 1.0))
        val saved = save(MAKEINE)
        val fromCatalog = catalog.saveCover(saved.id, jpeg())

        identify.identifyFiles(saved.id, "Makeine", mapOf(id to 1.0), CoverChoice.FILE)

        assertNull(identify.fileCover(id))
        assertEquals(fromCatalog, review.pending.first().single().coverPath)
    }

    @Test
    fun `la portada que llega despues de aprobar tambien se ve`() = runBlocking {
        val id = test.import("a.epub", volume("Makeine", 1.0))
        val saved = save(MAKEINE)
        identify.identifyFiles(saved.id, "Makeine", mapOf(id to 1.0), CoverChoice.FILE)
        approveAll()

        val path = catalog.saveCover(saved.id, jpeg())

        assertEquals(path, shelf().single().volumes.single().coverPath)
    }

    @Test
    fun `identificar una serie conserva tomos, estados, progreso y marcadores`() = runBlocking {
        val first = test.import("a.epub", volume("COTE 2nd Year", 1.0))
        test.import("b.epub", volume("COTE 2nd Year", 2.0))
        read(first, progression = 0.5, at = 10)
        approveAll()
        val before = shelf().single()
        val saved = save(COTE_SECOND_YEAR.copy(authors = listOf("Kinugasa Shougo")))

        identify.identifySeries(before.id, saved.id, COTE_SECOND_YEAR.mainTitle)

        val after = shelf().single()
        assertEquals(before.id, after.id)
        assertEquals(COTE_SECOND_YEAR.mainTitle, after.title)
        assertEquals("Classroom of the Elite: 2nd Year", after.secondTitle)
        assertEquals(saved.id, after.catalogEntryId)
        assertEquals(before.volumes, after.volumes)
        assertTrue("COTE 2nd Year" in after.otherTitles)
        assertEquals(listOf("Kinugasa Shougo"), database.seriesDao().authors(after.id))
        assertEquals(ReadingStatus.READING, statuses().first())
        assertTrue(lookups.waiting().isEmpty())
    }

    @Test
    fun `identificar otra vez quita los nombres de la obra equivocada`() = runBlocking {
        test.import("COTE 2nd Year 01.epub", volume("COTE 2nd Year", 1.0))
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        approveAll()

        identify.identifySeries(
            shelf().single().id,
            save(COTE_SECOND_YEAR).id,
            "Classroom of the Elite: 2nd Year"
        )

        val series = shelf().single()
        assertEquals("Classroom of the Elite: 2nd Year", series.title)
        // El último es el que traía el archivo: con él se encuentran los tomos siguientes.
        assertEquals(
            setOf(COTE_SECOND_YEAR.mainTitle, "COTE 2nd Year"),
            series.otherTitles.toSet()
        )
    }

    @Test
    fun `los tomos por aprobar siguen a su serie al identificarla otra vez`() = runBlocking {
        test.import("a.epub", volume("COTE 2nd Year", 1.0))
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        approveAll()
        test.import("b.epub", volume("COTE 2nd Year", 2.0))
        val seriesId = shelf().single().id

        identify.identifySeries(seriesId, save(COTE_SECOND_YEAR).id, "COTE")

        val group = review.entries.first().single() as ReviewEntry.SeriesGroup
        assertEquals(seriesId, group.seriesId)
    }

    @Test
    fun `la portada de la obra equivocada se cambia y la del archivo no`() = runBlocking {
        test.import("a.epub", volume("COTE 2nd Year", 1.0).copy(cover = image()))
        test.import("b.epub", volume("COTE 2nd Year", 2.0))
        val wrong = lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        catalog.saveCover(checkNotNull(wrong).id, jpeg())
        approveAll()
        val own = shelf().single().volumes.first().coverPath
        val right = save(COTE_SECOND_YEAR)
        val rightCover = catalog.saveCover(right.id, jpeg())

        identify.identifySeries(shelf().single().id, right.id, "COTE")

        assertEquals(listOf(own, rightCover), shelf().single().volumes.map { it.coverPath })
        assertEquals(
            listOf(CoverSource.FILE, CoverSource.CATALOG),
            shelf().single().volumes.map { database.seriesDao().volume(it.id)?.coverSource }
        )
    }

    @Test
    fun `identificar como una serie que ya esta las une`() = runBlocking {
        val twoSeries = twoSeriesOfTheSameWork()

        val result = identify.identifySeries(twoSeries.repeated, twoSeries.entryId, "Makeine")

        assertEquals(twoSeries.original, result?.seriesId)
        val series = shelf().single()
        assertEquals("Makeine", series.title)
        assertEquals(listOf(1.0, 2.0, 3.0), series.volumes.map { it.number })
        assertEquals(
            listOf(setOf("a.epub"), setOf("b.epub", "otro b.epub"), setOf("otro c.epub")),
            series.volumes.map { volume -> volume.files.map { it.fileName }.toSet() }
        )
        // Del tomo repetido queda lo más avanzado y lo último que se leyó.
        assertEquals(ReadingStatus.FINISHED, statuses()[1])
        assertEquals(
            series.volumes[1].files.single { it.fileName == "otro b.epub" }.fileId,
            database.seriesDao().volume(series.volumes[1].id)?.lastReadFileId
        )
        // Se sigue encontrando por los nombres de las dos.
        assertTrue(
            series.otherTitles.containsAll(
                listOf("Too Many Losing Heroines!", "Demasiadas heroínas")
            )
        )
    }

    @Test
    fun `deshacer una union devuelve las dos series como estaban`() = runBlocking {
        val twoSeries = twoSeriesOfTheSameWork()
        val before = shelf()
        val volumesBefore = volumeRows()

        val result = identify.identifySeries(twoSeries.repeated, twoSeries.entryId, "Makeine")
        identify.undo(checkNotNull(result))

        assertEquals(before.map { it.sorted() }, shelf().map { it.sorted() })
        assertEquals(volumesBefore, volumeRows())
        assertEquals(1, database.bookmarkDao().byFile(twoSeries.bookmarked).size)
    }

    @Test
    fun `unir una serie favorita conserva la marca y deshacer la devuelve a su sitio`() =
        runBlocking {
            val two = twoSeriesOfTheSameWork()
            seriesRepository.setFavorite(two.repeated, true)

            val done = identify.identifySeries(two.repeated, two.entryId, "Makeine")

            assertEquals(listOf(two.original to true), favorites())
            identify.undo(checkNotNull(done))
            assertEquals(listOf(two.original to false, two.repeated to true), favorites())
        }

    @Test
    fun `cambiar la portada borra el color del lomo`() = runBlocking {
        val two = twoSeriesOfTheSameWork()
        paintSpines()

        catalog.saveCover(two.entryId, jpeg())

        // El tomo que no tenía portada recibe la de la obra: su color ya no vale.
        val volumes = shelf().single { it.id == two.original }.volumes
        assertNotNull(volumes.first().coverPath)
        assertEquals(listOf(null, null), volumes.map { it.spineColor })
    }

    @Test
    fun `al unir dos tomos el color viaja con su portada`() = runBlocking {
        val two = twoSeriesOfTheSameWork()
        val repeatedTwo = checkNotNull(database.seriesDao().volume(two.repeated, 2.0))
        database.seriesDao().update(
            repeatedTwo.copy(
                coverPath = "/dos.jpg",
                coverSource = CoverSource.FILE,
                spineColor = 0x123456
            )
        )

        identify.identifySeries(two.repeated, two.entryId, "Makeine")

        val volume = shelf().single().volumes.single { it.number == 2.0 }
        assertEquals("/dos.jpg", volume.coverPath)
        assertEquals(0x123456, volume.spineColor)
    }

    @Test
    fun `al unir dos tomos gana la imagen que eligio el usuario`() = runBlocking {
        val two = twoSeriesOfTheSameWork()
        val series = database.seriesDao()
        val original = checkNotNull(series.volume(two.original, 2.0)).id
        val repeated = checkNotNull(series.volume(two.repeated, 2.0)).id
        series.updateCover(original, "/archivo.jpg", CoverSource.FILE)
        series.updateCover(repeated, "/mia.jpg", CoverSource.USER)

        val done = identify.identifySeries(two.repeated, two.entryId, "Makeine")

        assertEquals("/mia.jpg", series.volume(original)?.coverPath)
        assertEquals(CoverSource.USER, series.volume(original)?.coverSource)

        identify.undo(checkNotNull(done))
        assertEquals("/archivo.jpg", series.volume(original)?.coverPath)
        assertEquals("/mia.jpg", series.volume(repeated)?.coverPath)
    }

    @Test
    fun `deshacer conserva la portada elegida mientras tanto`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val series = database.seriesDao()
        val done = identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 2.0)

        series.updateCover(mixed.wrongVolume, "/mia.jpg", CoverSource.USER)
        identify.undo(checkNotNull(done))

        val volume = checkNotNull(series.volume(mixed.wrongVolume))
        assertEquals(mixed.wrong, volume.seriesId)
        assertEquals("/mia.jpg", volume.coverPath)
        assertEquals(CoverSource.USER, volume.coverSource)
        assertNull(volume.spineColor)
    }

    @Test
    fun `deshacer no deja la portada de la obra equivocada`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val series = database.seriesDao()
        series.updateCover(mixed.wrongVolume, "/archivo.jpg", CoverSource.FILE)
        val done = identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 2.0)

        series.updateCover(mixed.wrongVolume, "/obra.jpg", CoverSource.CATALOG)
        identify.undo(checkNotNull(done))

        assertEquals("/archivo.jpg", series.volume(mixed.wrongVolume)?.coverPath)
    }

    @Test
    fun `deshacer no toca los libros que entraron despues`() = runBlocking {
        test.import("a.epub", volume("Makeine", 1.0))
        approveAll()
        val result =
            identify.identifySeries(shelf().single().id, save(MAKEINE).id, MAKEINE.mainTitle)
        test.import("b.epub", volume("Makeine", 2.0))
        approveAll()

        identify.undo(checkNotNull(result))

        val series = shelf().single()
        assertEquals("Makeine", series.title)
        assertNull(series.catalogEntryId)
        assertEquals(listOf(1.0, 2.0), series.volumes.map { it.number })
    }

    @Test
    fun `la misma obra en otro catalogo va a la misma serie`() = runBlocking {
        val inOther = MAKEINE.copy(source = CatalogSource.MANGAUPDATES, externalId = "9")
        test.import("a.epub", volume("Too Many Losing Heroines!", 1.0))
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(inOther))
        approveAll()
        val id = test.import("x91k.epub")

        identify.identifyFiles(
            save(MAKEINE).id,
            MAKEINE.mainTitle,
            mapOf(id to 2.0),
            CoverChoice.FILE
        )
        approveAll()

        assertEquals(listOf(1.0, 2.0), shelf().single().volumes.map { it.number })
    }

    @Test
    fun `identificar con otro catalogo une las series y se puede deshacer`() = runBlocking {
        val two = twoSeriesOfTheSameWork()
        val before = shelf().map { it.sorted() }
        val inOther = MAKEINE.copy(source = CatalogSource.MANGAUPDATES, externalId = "9")

        val done =
            checkNotNull(
                identify.identifySeries(two.repeated, save(inOther).id, MAKEINE.mainTitle)
            )

        assertEquals(two.original, done.seriesId)
        assertEquals(listOf(1.0, 2.0, 3.0), shelf().single().volumes.map { it.number })

        identify.undo(done)
        assertEquals(before, shelf().map { it.sorted() })
    }

    @Test
    fun `identificar una serie que ya no esta no hace nada`() = runBlocking {
        assertNull(identify.identifySeries(99, save(MAKEINE).id, "Makeine"))
        assertEquals(emptyList<ShelfSeries>(), shelf())
    }

    @Test
    fun `aceptar una sugerencia quita la tarjeta y deshacer la devuelve`() = runBlocking {
        val suggestion = suggestion()

        val result =
            identify.identifySeries(
                suggestion.seriesId,
                checkNotNull(suggestion.entryId),
                checkNotNull(suggestion.workTitle)
            )
        assertTrue(review.entries.first().isEmpty())
        assertEquals(MAKEINE.mainTitle, shelf().single().title)

        identify.undo(checkNotNull(result))
        assertEquals(suggestion, review.entries.first().single())
    }

    @Test
    fun `una sugerencia descartada no vuelve, tampoco al aprobar otro tomo`() = runBlocking {
        val suggestion = suggestion()

        identify.dismissSuggestion(suggestion.seriesId)
        assertTrue(review.entries.first().isEmpty())
        test.import("b.epub", volume("Too Many Losing Heroines!", 2.0))
        approveAll()

        assertTrue(lookups.waiting().isEmpty())
        assertTrue(review.entries.first().isEmpty())

        identify.restoreSuggestion(suggestion.seriesId)
        assertEquals(suggestion, review.entries.first().single())
    }

    @Test
    fun `elegir entre las opciones de una serie quita la tarjeta`() = runBlocking {
        test.import("a.epub", volume("COTE 2nd Year", 1.0))
        approveAll()
        lookups.saveResult(
            lookups.waiting().single(),
            LookupResult.Options(listOf(ScoredWork(COTE_SECOND_YEAR, 0.5)))
        )
        val suggestion = review.entries.first().single() as ReviewEntry.Suggestion
        val option = catalog.optionsForSeries(suggestion.seriesId).single()

        assertNotNull(identify.identifySeries(suggestion.seriesId, option.id, "COTE"))

        assertTrue(review.entries.first().isEmpty())
    }

    @Test
    fun `un tomo mal puesto pasa a su serie con su progreso`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val status = ReadingStatusRepository(database, Clock.System)
        status.setStatus(mixed.wrongVolume, ReadingStatus.READING)

        val done = identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 2.0)

        assertEquals(mixed.right, done?.seriesId)
        assertNull(done?.goneSeriesId)
        val right = shelf().single { it.id == mixed.right }
        assertEquals(listOf(1.0, 2.0), right.volumes.map { it.number })
        val moved = right.volumes.last()
        assertEquals(mixed.wrongVolume, moved.id)
        assertEquals(ReadingStatus.READING, moved.status)
        assertEquals(0.4, moved.progression)
    }

    @Test
    fun `los demas tomos no cambian`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val before = shelf().single { it.id == mixed.wrong }

        identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 2.0)

        val after = shelf().single { it.id == mixed.wrong }
        assertEquals(before.copy(volumes = before.volumes.dropLast(1)), after)
    }

    @Test
    fun `si la obra no esta en el estante el tomo estrena serie y se puede deshacer`() =
        runBlocking {
            val mixed = seriesWithWrongVolume()
            seriesRepository.setFavorite(mixed.wrong, true)
            val before = shelf()
            val entryId = save(COTE_SECOND_YEAR).id

            val done = identify.identifyVolume(mixed.wrongVolume, entryId, "COTE", 4.0)

            val created = shelf().single { it.id !in listOf(mixed.wrong, mixed.right) }
            assertEquals(created.id, done?.seriesId)
            assertEquals("COTE", created.title)
            assertEquals(entryId, created.catalogEntryId)
            assertEquals(listOf(4.0), created.volumes.map { it.number })
            // Eran de la otra serie, no de este tomo.
            assertFalse(created.isFavorite)

            identify.undo(checkNotNull(done))
            assertEquals(before.map { it.sorted() }, shelf().map { it.sorted() })
        }

    @Test
    fun `si la serie se queda vacia desaparece, y deshacer la devuelve`() = runBlocking {
        test.import("a.epub", volume("Too Many Losing Heroines!", 1.0))
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        approveAll()
        val right = shelf().single()
        approvals.approve(listOf(test.import("b.epub", volume("Un archivo raro", null))))
        val lonely = shelf().single { it.id != right.id }
        seriesRepository.setFavorite(lonely.id, true)
        val before = shelf()

        val done =
            identify.identifyVolume(
                lonely.volumes.single().id,
                checkNotNull(right.catalogEntryId),
                "Makeine",
                2.0
            )

        val joined = shelf().single()
        assertEquals(right.id, joined.id)
        assertEquals(listOf(1.0, 2.0), joined.volumes.map { it.number })
        assertTrue(joined.isFavorite)
        assertEquals(lonely.id, done?.goneSeriesId)

        identify.undo(checkNotNull(done))
        assertEquals(before.map { it.sorted() }, shelf().map { it.sorted() })
    }

    @Test
    fun `deshacer conserva lo que se leyo mientras tanto`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val neighbour = shelf().single { it.id == mixed.wrong }.volumes.first().id
        val done = identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 2.0)

        val status = ReadingStatusRepository(database, Clock.System)
        status.setStatus(mixed.wrongVolume, ReadingStatus.FINISHED)
        status.setStatus(neighbour, ReadingStatus.READING)
        seriesRepository.setFavorite(mixed.right, true)
        identify.undo(checkNotNull(done))

        val wrong = shelf().single { it.id == mixed.wrong }
        assertEquals(listOf(1.0, 2.0, 3.0), wrong.volumes.map { it.number })
        assertEquals(
            listOf(ReadingStatus.READING, ReadingStatus.PENDING, ReadingStatus.FINISHED),
            wrong.volumes.map { it.status }
        )
        assertTrue(shelf().single { it.id == mixed.right }.isFavorite)
    }

    @Test
    fun `al separar dos tomos juntados, lo leido se queda con su archivo`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val done = identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 1.0)
        val joined = shelf().single { it.id == mixed.right }.volumes.single()

        // Se lee el archivo que venía de la otra serie.
        val read = joined.files.single { it.fileName == "3.epub" }.fileId
        database.seriesDao().updateLastReadFile(joined.id, read)
        ReadingStatusRepository(database, Clock.System).setStatus(joined.id, ReadingStatus.FINISHED)
        identify.undo(checkNotNull(done))

        val moved = shelf().single { it.id == mixed.wrong }.volumes.last()
        assertEquals(ReadingStatus.FINISHED, moved.status)
        assertEquals(read, moved.lastReadFileId)
        val stayed = shelf().single { it.id == mixed.right }.volumes.single()
        assertEquals(ReadingStatus.PENDING, stayed.status)
        assertNull(stayed.lastReadFileId)
    }

    @Test
    fun `si ese tomo ya existe se juntan los archivos`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val before = shelf()

        val done = identify.identifyVolume(mixed.wrongVolume, mixed.entryId, "Makeine", 1.0)

        val volume = shelf().single { it.id == mixed.right }.volumes.single()
        assertEquals(setOf("a.epub", "3.epub"), volume.files.map { it.fileName }.toSet())

        identify.undo(checkNotNull(done))
        assertEquals(before.map { it.sorted() }, shelf().map { it.sorted() })
    }

    @Test
    fun `corregir solo el numero deja el tomo en su serie`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        val right = shelf().single { it.id == mixed.right }

        val done =
            identify.identifyVolume(right.volumes.single().id, mixed.entryId, right.title, 7.0)

        val after = shelf().single { it.id == done?.seriesId }
        assertEquals(right.title, after.title)
        assertEquals(listOf(7.0), after.volumes.map { it.number })
        assertEquals(2, shelf().size)
    }

    @Test
    fun `entra en la serie que ya se llama asi aunque no este identificada`() = runBlocking {
        val mixed = seriesWithWrongVolume()
        test.import("otro.epub", volume("COTE", 1.0))
        approveAll()
        val sameName = shelf().single { it.title == "COTE" }

        val done =
            identify.identifyVolume(mixed.wrongVolume, save(COTE_SECOND_YEAR).id, "COTE", 2.0)

        assertEquals(sameName.id, done?.seriesId)
        assertEquals(
            listOf(1.0, 2.0),
            shelf().single { it.id == sameName.id }.volumes.map { it.number }
        )
    }

    @Test
    fun `los libros por aprobar no siguen a un solo tomo`() = runBlocking {
        val first = test.import("1.epub", volume("COTE 2nd Year", 1.0))
        val wrong = save(MAKEINE)
        identify.identifyFiles(wrong.id, "Makeine", mapOf(first to 1.0), CoverChoice.FILE)
        approveAll()
        val pending = test.import("2.epub", volume("Too Many Losing Heroines!", 2.0))
        identify.identifyFiles(wrong.id, "Makeine", mapOf(pending to 2.0), CoverChoice.FILE)

        identify.identifyVolume(
            shelf().single().volumes.single().id,
            save(COTE_SECOND_YEAR).id,
            "COTE",
            1.0
        )

        assertEquals(wrong.id, review.pending.first().single().catalogEntryId)
    }

    @Test
    fun `identificar un tomo que ya no esta no hace nada`() = runBlocking {
        assertNull(identify.identifyVolume(99, save(MAKEINE).id, "Makeine", 1.0))
    }

    private class MixedSeries(
        val right: Long,
        val entryId: Long,
        val wrong: Long,
        val wrongVolume: Long
    )

    /** Una serie de tres tomos en la que el último es, en realidad, de la otra serie. */
    private suspend fun seriesWithWrongVolume(): MixedSeries {
        test.import("a.epub", volume("Too Many Losing Heroines!", 1.0))
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        approveAll()
        val right = shelf().single()
        test.import("1.epub", volume("Overlord", 1.0))
        test.import("2.epub", volume("Overlord", 2.0))
        read(test.import("3.epub", volume("Overlord", 3.0)), progression = 0.4, at = 10)
        approveAll()
        val wrong = shelf().single { it.id != right.id }
        return MixedSeries(
            right.id,
            checkNotNull(right.catalogEntryId),
            wrong.id,
            wrong.volumes.last().id
        )
    }

    private class TwoSeries(
        val original: Long,
        val repeated: Long,
        val entryId: Long,
        val bookmarked: Long
    )

    /** Dos series que son la misma obra. Las dos tienen el tomo 2. */
    private suspend fun twoSeriesOfTheSameWork(): TwoSeries {
        test.import("a.epub", volume("Too Many Losing Heroines!", 1.0))
        read(test.import("b.epub", volume("Too Many Losing Heroines!", 2.0)), 0.3, at = 10)
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        approveAll()
        val original = shelf().single()

        val repeatedFile = test.import("otro b.epub", volume("Demasiadas heroínas", 2.0))
        test.import("otro c.epub", volume("Demasiadas heroínas", 3.0))
        read(repeatedFile, progression = 0.9, at = 20)
        database.bookmarkDao().insert(
            BookmarkEntity(
                fileId = repeatedFile,
                locatorJson = "{}",
                createdAt = Instant.fromEpochSeconds(1)
            )
        )
        approveAll()
        val repeated = shelf().single { it.id != original.id }
        ReadingStatusRepository(
            database,
            Clock.System
        ).setStatus(repeated.volumes.first().id, ReadingStatus.FINISHED)
        return TwoSeries(
            original.id,
            repeated.id,
            checkNotNull(original.catalogEntryId),
            repeatedFile
        )
    }

    private suspend fun suggestion(): ReviewEntry.Suggestion {
        test.import("a.epub", volume("Too Many Losing Heroines!", 1.0))
        approveAll()
        lookups.saveResult(lookups.waiting().single(), LookupResult.Clear(MAKEINE))
        return review.entries.first().single() as ReviewEntry.Suggestion
    }

    private suspend fun approveAll() = approvals.approve(review.approvable())

    private suspend fun shelf(): List<ShelfSeries> = seriesRepository.shelf.first()

    /** El orden de los nombres no importa. */
    private fun ShelfSeries.sorted() = copy(otherTitles = otherTitles.sorted())

    private suspend fun favorites() = shelf().sortedBy { it.id }.map { it.id to it.isFavorite }

    private suspend fun paintSpines() = shelf().flatMap { it.volumes }.forEach { volume ->
        val row = checkNotNull(database.seriesDao().volume(volume.id))
        database.seriesDao().update(row.copy(spineColor = 0x123456))
    }

    private suspend fun statuses(): List<ReadingStatus> = shelf().single().volumes.map { it.status }

    private suspend fun volumeRows() =
        shelf().flatMap { it.volumes }.map { database.seriesDao().volume(it.id) }

    private suspend fun save(work: CatalogWork): SavedWork = catalog.save(listOf(work)).single()

    private suspend fun read(fileId: Long, progression: Double, at: Long) =
        database.readingProgressDao().save(
            ReadingProgressEntity(fileId, "{}", null, progression, 0, Instant.fromEpochSeconds(at))
        )

    private fun image() = Bitmap.createBitmap(60, 90, Bitmap.Config.ARGB_8888)

    private fun jpeg(): ByteArray = ByteArrayOutputStream().also {
        image().compress(Bitmap.CompressFormat.JPEG, 90, it)
    }.toByteArray()
}
