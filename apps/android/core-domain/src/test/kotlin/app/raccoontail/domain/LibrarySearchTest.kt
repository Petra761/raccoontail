package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class LibrarySearchTest {
    private val makeine =
        series(
            volume(1.0, ReadingStatus.FINISHED).named("m4k3ine001.epub"),
            volume(2.0, ReadingStatus.READING, readAt = 20).named("m4k3ine002.epub"),
            volume(3.0).named("Makiene-V03-Vlady.epub"),
            id = 1,
            title = "Make Heroine ga Oosugiru!"
        ).copy(otherTitles = listOf("負けヒロインが多すぎる!", "Too Many Losing Heroines!", "makeine"))
    private val reZero = series(volume(1.0), id = 2, title = "Re:Zero kara Hajimeru")
    private val book =
        series(volume(null).named("orwell.epub"), id = 3, title = "Rebelión en la granja")

    @Test
    fun `encuentra la serie por cualquiera de sus titulos y dice con cual`() {
        val result = find("losing").series.single()

        assertEquals(makeine, result.series)
        assertEquals("Too Many Losing Heroines!", result.match.text)
        assertEquals(MatchSource.OTHER_TITLE, result.match.source)
        assertEquals(listOf("Losing"), result.match.highlighted())
    }

    @Test
    fun `si coincide el titulo principal es ese el que cuenta`() {
        val match = find("heroine").series.single().match

        assertEquals(MatchSource.MAIN_TITLE, match.source)
        assertEquals("Make Heroine ga Oosugiru!", match.text)
    }

    @Test
    fun `no importan el orden, las mayusculas, las tildes ni los signos`() {
        assertEquals(listOf(makeine), find("OOSUGIRU make").series.map { it.series })
        assertEquals(listOf(book), find("rebelion granja").volumes.map { it.series })
        for (query in listOf("rezero", "re zero", "Re:Zero")) {
            assertEquals(query, listOf(reZero), find(query).series.map { it.series })
        }
    }

    @Test
    fun `resalta la parte que coincide aunque lleve signos o tildes`() {
        assertEquals(listOf("Re:Zero"), find("rezero").series.single().match.highlighted())
        val granja = checkNotNull(find("rebelion").volumes.single().match)
        assertEquals(listOf("Rebelión"), granja.highlighted())
        assertEquals(listOf("ヒロイン"), find("ヒロイン").series.single().match.highlighted())
    }

    @Test
    fun `en japones una marca distinta es otra letra`() {
        assertTrue(find("ビロイン").isEmpty)
    }

    @Test
    fun `todas las palabras tienen que estar en el mismo titulo`() {
        assertTrue(find("losing oosugiru").isEmpty)
    }

    @Test
    fun `con el numero de un tomo muestra ese tomo`() {
        for (query in listOf("makeine 3", "makeine tomo 3", "Losing Heroines vol. 3")) {
            val results = find(query)
            assertEquals(query, listOf(3.0), results.volumes.map { it.volume.number })
            assertEquals(query, listOf(makeine), results.series.map { it.series })
        }
    }

    @Test
    fun `si no tiene ese tomo queda la serie`() {
        val results = find("makeine 9")

        assertEquals(listOf(makeine), results.series.map { it.series })
        assertTrue(results.volumes.isEmpty())
    }

    @Test
    fun `el nombre de un archivo encuentra su tomo y su serie`() {
        val results = find("m4k3ine001")

        val volume = results.volumes.single()
        assertEquals(1.0, volume.volume.number)
        assertEquals(MatchSource.FILE_NAME, volume.match?.source)
        assertEquals("m4k3ine001.epub", volume.match?.text)
        assertEquals(makeine, results.series.single().series)
        assertEquals(MatchSource.FILE_NAME, results.series.single().match.source)
    }

    @Test
    fun `si coinciden varios archivos basta con la serie`() {
        val results = find("m4k3ine")

        assertEquals(listOf(makeine), results.series.map { it.series })
        assertTrue(results.volumes.isEmpty())
    }

    @Test
    fun `la extension del archivo no cuenta`() {
        assertTrue(find("epub").isEmpty)
    }

    @Test
    fun `con el titulo solo muestra el tomo por el que se va`() {
        assertEquals(listOf(2.0), find("losing").volumes.map { it.volume.number })
    }

    @Test
    fun `una serie terminada no ofrece ningun tomo`() {
        val finished = series(volume(1.0, ReadingStatus.FINISHED), id = 5, title = "Overlord")

        val results = LibrarySearch(listOf(finished), emptyList()).find("overlord")

        assertEquals(listOf(finished), results.series.map { it.series })
        assertTrue(results.volumes.isEmpty())
    }

    @Test
    fun `si coinciden muchas series no llena la lista de tomos`() {
        val many = List(4) { series(volume(1.0), id = it + 1L, title = "Sword $it") }

        val results = LibrarySearch(many, emptyList()).find("sword")

        assertEquals(4, results.series.size)
        assertTrue(results.volumes.isEmpty())
    }

    @Test
    fun `un libro suelto sale con los tomos, tambien por su archivo`() {
        val byTitle = find("granja")
        assertTrue(byTitle.series.isEmpty())
        assertEquals(book, byTitle.volumes.single().series)

        assertEquals("orwell.epub", find("orwell").volumes.single().match?.text)
    }

    @Test
    fun `primero los titulos que empiezan por lo escrito y despues lo mas reciente`() {
        val shelf =
            listOf(
                series(volume(1.0, readAt = 30), id = 1, title = "El gran Overlord"),
                series(volume(1.0, readAt = 10), id = 2, title = "Overlord viejo"),
                series(volume(1.0, readAt = 20), id = 3, title = "Overlord nuevo")
            )

        val results = LibrarySearch(shelf, emptyList()).find("overlord")

        assertEquals(listOf(3L, 2L, 1L), results.series.map { it.series.id })
    }

    @Test
    fun `cuenta los libros en revision que coinciden`() {
        val pending =
            listOf(
                pendingBook("makeine", 4.0, "m4k3ine004.epub"),
                pendingBook("Otra", 1.0, "makeine 05.epub"),
                pendingBook("Overlord", 1.0, "overlord.epub")
            )
        val search = LibrarySearch(emptyList(), pending)

        assertEquals(2, search.find("makeine").pendingCount)
        assertEquals(1, search.find("makeine 4").pendingCount)
        assertEquals(0, search.find("xyz").pendingCount)
    }

    @Test
    fun `sin letras ni numeros no encuentra nada`() {
        for (query in listOf("", "   ", "!?")) assertTrue(query, find(query).isEmpty)
    }

    private fun find(query: String) =
        LibrarySearch(listOf(makeine, reZero, book), emptyList()).find(query)

    private fun SearchMatch.highlighted() = ranges.map { text.substring(it) }

    private fun ShelfVolume.named(fileName: String) =
        copy(files = files.map { it.copy(fileName = fileName) })

    private fun pendingBook(title: String, number: Double, fileName: String) = PendingBook(
        fileId = 1,
        uri = "content://1",
        fileName = fileName,
        title = title,
        volumeNumber = number,
        kind = SeriesKind.LIGHT_NOVEL
    )
}
