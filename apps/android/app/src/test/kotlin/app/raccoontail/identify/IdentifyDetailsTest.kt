package app.raccoontail.identify

import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.TitleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

private const val ENTRY = 7L

class IdentifyDetailsTest {
    private val saved =
        SavedWork(
            id = ENTRY,
            work =
                CatalogWork(
                    source = CatalogSource.ANILIST,
                    externalId = "1",
                    kind = SeriesKind.LIGHT_NOVEL,
                    titles = listOf(CatalogTitle("Make Heroine", TitleType.ROMAJI))
                ),
            coverPath = null
        )
    private val wrong = series(1, "Overlord", volumes = 3)

    @Test
    fun `un tomo que pasa a una serie del estante respeta como se llama`() {
        val right = series(2, "Makeine", volumes = 1, entryId = ENTRY)

        val details = volumeDetails(saved, wrong, wrong.volumes[2], listOf(wrong, right))

        assertEquals("Makeine", details.currentTitle)
        assertTrue(details.keepTitle)
        assertEquals(right, details.seriesToJoin)
        assertEquals(listOf(1.0), details.ownedVolumes("Makeine", listOf(1.0)))
        assertEquals(emptyList<Double>(), details.ownedVolumes("Makeine", listOf(2.0)))
    }

    @Test
    fun `un tomo de una obra nueva no se une a nada`() {
        val details = volumeDetails(saved, wrong, wrong.volumes[2], listOf(wrong))

        assertFalse(details.keepTitle)
        assertNull(details.seriesToJoin)
        assertEquals(emptyList<Double>(), details.ownedVolumes("Make Heroine", listOf(3.0)))
    }

    @Test
    fun `corregir el numero de un tomo no avisa de el mismo`() {
        val own = series(2, "Makeine", volumes = 2, entryId = ENTRY)

        val details = volumeDetails(saved, own, own.volumes[1], listOf(own))

        assertNull(details.seriesToJoin)
        assertEquals(emptyList<Double>(), details.ownedVolumes("Makeine", listOf(2.0)))
        assertEquals(listOf(1.0), details.ownedVolumes("Makeine", listOf(1.0)))
    }

    private fun series(id: Long, title: String, volumes: Int, entryId: Long? = null) = ShelfSeries(
        id = id,
        title = title,
        otherTitles = emptyList(),
        kind = SeriesKind.LIGHT_NOVEL,
        catalogEntryId = entryId,
        volumes =
            List(volumes) {
                ShelfVolume(id = id * 10 + it, number = it + 1.0, files = emptyList())
            }
    )
}
