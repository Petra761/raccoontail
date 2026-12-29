package app.raccoontail.domain

import kotlin.time.Instant
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ReviewListTest {
    @Test
    fun `agrupa por serie y ordena los tomos`() {
        val list =
            reviewList(
                listOf(
                    book(1, "Overlord", 10.0),
                    book(2, "COTE", 4.5),
                    book(3, "OVERLORD!", 2.0),
                    book(4, "COTE", 4.0)
                ),
                shelf = emptyList()
            )

        val groups = list.map { it as ReviewEntry.SeriesGroup }
        assertEquals(listOf("COTE", "OVERLORD!"), groups.map { it.title })
        assertEquals(listOf(listOf(4L, 2L), listOf(3L, 1L)), groups.map { it.fileIds })
        assertEquals(4, list.readyBooks.size)
    }

    @Test
    fun `lo que hay que comprobar no se aprueba con el grupo`() {
        val group = group(book(1, "Overlord", 1.0), book(2, "Overlord", null, needsCheck = true))

        assertEquals(listOf(1L), group.ready.map { it.fileId })
    }

    @Test
    fun `de dos archivos del mismo tomo solo se aprueba uno`() {
        val group =
            group(book(1, "Overlord", 1.0), book(2, "Overlord", 1.0), book(3, "Overlord", 2.0))

        assertEquals(listOf(1L, 3L), group.ready.map { it.fileId })
        assertTrue(group.isRepeated(group.books[1]))
    }

    @Test
    fun `se une a la serie del estante por cualquiera de sus titulos`() {
        val shelf = listOf(shelfSeries("Too Many Losing Heroines!", "Make Heroine ga Oosugiru!"))

        val group = group(book(1, "Make heroine ga oosugiru", 6.0), shelf = shelf)

        assertEquals("Too Many Losing Heroines!", group.title)
        assertEquals(7L, group.seriesId)
    }

    @Test
    fun `el titulo principal manda sobre los otros titulos`() {
        val shelf =
            listOf(shelfSeries("Otra", "Overlord", id = 1), shelfSeries("Overlord", id = 2))

        assertEquals(2L, group(book(1, "Overlord", 6.0), shelf = shelf).seriesId)
    }

    @Test
    fun `un tomo que ya esta en el estante se muestra aparte`() {
        val shelf = listOf(shelfSeries("Overlord", volume = shelfVolume(file(9, "es"))))

        val entry = reviewList(listOf(book(1, "Overlord", 1.0, "es")), shelf).single()

        entry as ReviewEntry.SameVolume
        assertEquals(9L, entry.current.fileId)
        assertTrue(entry.isSameLanguage)
    }

    @Test
    fun `si hay varios archivos se compara con el del mismo idioma o el ultimo leido`() {
        val volume = shelfVolume(file(8, "en"), file(9, "es", readAt = 5))
        val shelf = listOf(shelfSeries("Overlord", volume = volume))

        fun current(language: String?): Long {
            val entry = reviewList(listOf(book(1, "Overlord", 1.0, language)), shelf).single()
            return (entry as ReviewEntry.SameVolume).current.fileId
        }
        assertEquals(8L, current("en-US"))
        assertEquals(9L, current("fr"))
        assertEquals(9L, current(null))
    }

    @Test
    fun `un tomo dudoso no se da por repetido`() {
        val shelf = listOf(shelfSeries("Overlord", volume = shelfVolume(file(9, "es"))))

        val books = listOf(book(1, "Overlord", 1.0, needsCheck = true))

        assertTrue(reviewList(books, shelf).single() is ReviewEntry.SeriesGroup)
    }

    @Test
    fun `las copias y lo que no abre van al final`() {
        val list =
            reviewList(
                listOf(
                    book(1, "A", 1.0).copy(unreadableReason = UnreadableReason.DRM),
                    book(2, "A", 1.0).copy(copyOf = "a.epub"),
                    book(3, "A", 1.0),
                    book(
                        4,
                        "A",
                        1.0
                    ).copy(copyOf = "x", unreadableReason = UnreadableReason.DAMAGED)
                ),
                shelf = emptyList()
            )

        assertEquals(3L, (list[0] as ReviewEntry.SeriesGroup).books.single().fileId)
        assertEquals("a.epub", (list[1] as ReviewEntry.ExactCopy).originalName)
        assertEquals(
            listOf(UnreadableReason.DRM, UnreadableReason.DAMAGED),
            list.drop(2).map { (it as ReviewEntry.Unreadable).reason }
        )
    }

    @Test
    fun `lo que espera conexion se aprueba aparte`() {
        val list =
            reviewList(
                listOf(
                    book(1, "Overlord", 1.0).copy(lookup = LookupState.WAITING),
                    book(2, "COTE", 1.0)
                ),
                shelf = emptyList()
            )

        val waiting = list.map { it as ReviewEntry.SeriesGroup }.single { it.title == "Overlord" }
        assertEquals(listOf(1L), waiting.approvable.map { it.fileId })
        assertEquals(listOf(2L), list.readyBooks.map { it.fileId })
    }

    @Test
    fun `lo que tiene opciones no se aprueba sin elegir`() {
        val book = book(1, "COTE 2nd Year", 4.0).copy(optionCount = 1)

        assertEquals(emptyList<PendingBook>(), group(book).approvable)
        assertEquals(1, group(book.copy(catalogEntryId = 5)).approvable.size)
    }

    @Test
    fun `un libro no se une al manga que se llama igual`() {
        val manga =
            shelfSeries("Make Heroine @comic", "Too Many Losing Heroines!", id = 1)
                .copy(kind = SeriesKind.MANGA)
        val novel = shelfSeries("Make Heroine", "Too Many Losing Heroines!", id = 2)
        val book = book(1, "Too Many Losing Heroines!", 1.0)

        assertEquals(2L, group(book, shelf = listOf(manga, novel)).seriesId)
        assertEquals(null, group(book, shelf = listOf(manga)).seriesId)
    }

    @Test
    fun `un libro no se une a otra obra del catalogo`() {
        val shelf = listOf(shelfSeries("Overlord").copy(catalogEntryId = 5))
        val book = book(1, "Overlord", 1.0)

        assertEquals(null, group(book.copy(catalogEntryId = 6), shelf = shelf).seriesId)
        assertEquals(7L, group(book, shelf = shelf).seriesId)
    }

    @Test
    fun `se une a la serie de su misma obra aunque se llame distinto`() {
        val shelf = listOf(shelfSeries("Mi nombre").copy(catalogEntryId = 5))

        val book = book(1, "Overlord", 1.0).copy(catalogEntryId = 5)

        assertEquals(7L, group(book, shelf = shelf).seriesId)
    }

    @Test
    fun `un archivo sin tomo se agrupa con los de su serie`() {
        val extra = book(2, "Overlord", null, needsCheck = true).copy(kind = SeriesKind.OTHER)

        assertEquals(2, group(book(1, "Overlord", 1.0), extra).books.size)
    }

    @Test
    fun `las sugerencias van despues de los libros nuevos`() {
        val suggestion = ReviewEntry.Suggestion(7, "Overlord", workTitle = "Overlord", entryId = 5)

        val list = reviewList(listOf(book(1, "COTE", 1.0)), emptyList(), listOf(suggestion))

        assertEquals(suggestion, list.last())
        assertEquals(2, list.size)
    }

    @Test
    fun `una sugerencia trae las portadas de su serie`() {
        val volume = shelfVolume(file(9, "es")).copy(coverPath = "/overlord.jpg")
        val suggestion = ReviewEntry.Suggestion(7, "Overlord", workTitle = null, entryId = null)

        val list =
            reviewList(
                emptyList(),
                listOf(shelfSeries("Overlord", volume = volume)),
                listOf(suggestion)
            )

        assertEquals(listOf(suggestion.copy(covers = listOf("/overlord.jpg"))), list)
    }

    private fun group(vararg books: PendingBook, shelf: List<ShelfSeries> = emptyList()) =
        reviewList(books.toList(), shelf).single() as ReviewEntry.SeriesGroup

    private val ReviewEntry.SeriesGroup.fileIds get() = books.map { it.fileId }

    private fun book(
        id: Long,
        title: String,
        volumeNumber: Double?,
        language: String? = null,
        needsCheck: Boolean = false
    ) = PendingBook(
        fileId = id,
        uri = "content://$id",
        fileName = "$id.epub",
        title = title,
        volumeNumber = volumeNumber,
        kind = SeriesKind.LIGHT_NOVEL,
        language = language,
        needsCheck = needsCheck
    )

    private fun shelfSeries(
        title: String,
        vararg otherTitles: String,
        id: Long = 7,
        volume: ShelfVolume? = null
    ) = ShelfSeries(
        id = id,
        title = title,
        otherTitles = otherTitles.toList(),
        volumes = listOfNotNull(volume),
        kind = SeriesKind.LIGHT_NOVEL
    )

    private fun shelfVolume(vararg files: ShelfFile) =
        ShelfVolume(id = 1, number = 1.0, files.toList())

    private fun file(id: Long, language: String, readAt: Long? = null) = ShelfFile(
        fileId = id,
        uri = "content://$id",
        fileName = "$id.epub",
        language = language,
        isMissing = false,
        progression = null,
        lastReadAt = readAt?.let(Instant::fromEpochSeconds),
        bookmarkCount = 0
    )
}
