package app.raccoontail.importing

import app.raccoontail.catalog.Catalog
import app.raccoontail.catalog.CatalogException
import app.raccoontail.data.catalog.COTE_SECOND_YEAR
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.MAKEINE
import app.raccoontail.data.catalog.testWork
import app.raccoontail.data.database.testDatabase
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import java.io.IOException
import kotlin.time.Clock
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert.assertEquals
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
class CatalogSearchTest {
    private val context = RuntimeEnvironment.getApplication()
    private val database = testDatabase(context)
    private val saved = CatalogRepository(database, CoverFiles(context), Clock.System)
    private val covers = FakeCovers(jpeg())
    private val first = FakeCatalog(CatalogSource.ANILIST)
    private val second = FakeCatalog(CatalogSource.MANGAUPDATES)
    private val search = searchIn(first, second)

    @After
    fun closeDatabase() = database.close()

    @Test
    fun `muestra lo de todos los catalogos sin repetir, lo mas parecido primero`() = runBlocking {
        val other = testWork("Otra cosa", source = CatalogSource.MANGAUPDATES)
        first.answer = { listOf(COTE_SECOND_YEAR, MAKEINE) }
        second.answer = {
            listOf(MAKEINE.copy(source = CatalogSource.MANGAUPDATES, externalId = "9"), other)
        }

        val outcome = search.search("make heroine", SeriesKind.LIGHT_NOVEL)

        assertNull(outcome.problem)
        assertEquals(MAKEINE, outcome.works.first().work)
        assertEquals(
            setOf(MAKEINE, COTE_SECOND_YEAR, other),
            outcome.works.map { it.work }.toSet()
        )
    }

    @Test
    fun `buscar sin internet muestra lo ya consultado`() = runBlocking {
        saved.save(listOf(MAKEINE, COTE_SECOND_YEAR))
        first.answer = { throw CatalogException.NoConnection(IOException()) }
        second.answer = first.answer

        val outcome = search.search("losing heroines", SeriesKind.LIGHT_NOVEL)

        assertEquals(SearchProblem.OFFLINE, outcome.problem)
        assertEquals(listOf(MAKEINE), outcome.works.map { it.work })
    }

    @Test
    fun `si falla un catalogo se ve lo del otro`() = runBlocking {
        first.answer = { throw CatalogException.Busy(null) }
        second.answer = { listOf(MAKEINE) }

        val outcome = search.search("makeine", SeriesKind.LIGHT_NOVEL)

        assertEquals(SearchProblem.SOME_FAILED, outcome.problem)
        assertEquals(listOf(MAKEINE), outcome.works.map { it.work })
    }

    @Test
    fun `si fallan todos lo dice`() = runBlocking {
        first.answer = { throw CatalogException.Failed("caído") }
        second.answer = { throw CatalogException.NoConnection(IOException()) }

        val outcome = search.search("makeine", SeriesKind.LIGHT_NOVEL)

        assertEquals(SearchProblem.ALL_FAILED, outcome.problem)
        assertTrue(outcome.works.isEmpty())
    }

    @Test
    fun `elegir una obra trae los nombres que faltaban y su portada`() = runBlocking {
        val synonym = CatalogTitle("Demasiadas heroínas", TitleType.SYNONYM)
        val complete = MAKEINE.copy(titles = MAKEINE.titles + synonym)
        val catalog =
            object : Catalog by first {
                override suspend fun complete(work: CatalogWork) = complete
            }
        val id = saved.save(listOf(MAKEINE)).single().id

        val chosen = checkNotNull(searchIn(catalog).choose(id))

        assertEquals(id, chosen.id)
        assertEquals(complete, chosen.work)
        assertNotNull(chosen.coverPath)
        searchIn(catalog).choose(id)
        assertEquals(1, covers.downloads)
    }

    @Test
    fun `sin internet se elige con lo que ya se sabe`() = runBlocking {
        val offline =
            object : Catalog by first {
                override suspend fun complete(work: CatalogWork): CatalogWork =
                    throw CatalogException.NoConnection(IOException())
            }
        val work = saved.save(listOf(MAKEINE.copy(coverUrl = null))).single()

        assertEquals(work, searchIn(offline).choose(work.id))
        assertNull(searchIn(offline).choose(99))
    }

    private fun searchIn(vararg catalogs: Catalog) =
        CatalogSearch(saved, catalogs.toList(), CoverDownloads(covers.client, saved))
}
