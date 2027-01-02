package app.raccoontail.domain.backup

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.IgnoreReason
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LibraryMergeTest {
    private val now = at(1_000)

    @Test
    fun `en una biblioteca vacia entra todo`() {
        val backup =
            Library(listOf(series("Overlord", volume(1.0, file("a")))), listOf(file("suelto")))

        assertEquals(backup, merge(Library(), backup))
    }

    @Test
    fun `lo que solo esta en un lado se conserva`() {
        val local = Library(listOf(series("Overlord", volume(1.0, file("a")))))
        val backup = Library(listOf(series("Spice and Wolf", volume(1.0, file("b")))))

        assertEquals(
            listOf("Overlord", "Spice and Wolf"),
            merge(local, backup).series.map { it.title }
        )
    }

    @Test
    fun `los tomos de una misma serie se juntan`() {
        val local = Library(listOf(series("Overlord", volume(1.0, file("a")), localId = 7)))
        val backup =
            Library(listOf(series("overlord!", volume(1.0, file("b")), volume(2.0, file("c")))))

        val merged = merge(local, backup).series.single()

        assertEquals(7L, merged.localId)
        assertEquals("Overlord", merged.title)
        assertEquals(listOf(1.0, 2.0), merged.volumes.map { it.number })
        assertEquals(listOf("a", "b"), merged.volumes.first().files.map { it.fingerprint })
    }

    @Test
    fun `la misma obra es la misma serie aunque se llame distinto`() {
        val work = work("1", "Youkoso")
        val local = Library(listOf(series("Classroom", volume(1.0, file("a")), work = work)))
        val backup = Library(listOf(series("Youkoso", volume(2.0, file("b")), work = work)))

        val merged = merge(local, backup).series.single()

        assertEquals("Classroom", merged.title)
        assertEquals(listOf("Youkoso"), merged.otherTitles.map { it.text })
        assertEquals(2, merged.volumes.size)
    }

    @Test
    fun `dos obras del mismo catalogo no se juntan aunque se llamen igual`() {
        val local =
            Library(
                listOf(series("Overlord", volume(1.0, file("a")), work = work("1", "Overlord")))
            )
        val backup =
            Library(
                listOf(series("Overlord", volume(1.0, file("b")), work = work("2", "Overlord")))
            )

        assertEquals(2, merge(local, backup).series.size)
    }

    @Test
    fun `la obra de otro catalogo se junta por el nombre y no cambia`() {
        val anilist = work("1", "Overlord")
        val mangaUpdates = work("9", "Overlord", CatalogSource.MANGAUPDATES)
        val local = Library(listOf(series("Overlord", volume(1.0, file("a")), work = anilist)))
        val backup =
            Library(listOf(series("Overlord", volume(2.0, file("b")), work = mangaUpdates)))

        assertEquals(anilist, merge(local, backup).series.single().work)
    }

    @Test
    fun `la novela y el manga son series distintas`() {
        val local = Library(listOf(series("Overlord", volume(1.0, file("a")))))
        val backup =
            Library(
                listOf(series("Overlord", volume(1.0, file("b")), kind = SeriesKind.MANGA))
            )

        assertEquals(2, merge(local, backup).series.size)
    }

    @Test
    fun `un archivo no se repite aunque su serie tenga otro nombre`() {
        val local = Library(listOf(series("Makeine", volume(1.0, file("a")))))
        val backup =
            Library(
                listOf(
                    series(
                        "Too Many Losing Heroines",
                        volume(1.0, file("a")),
                        volume(2.0, file("b"))
                    )
                )
            )

        val merged = merge(local, backup).series.single()

        assertEquals("Makeine", merged.title)
        assertEquals(listOf("a", "b"), merged.volumes.flatMap { it.files }.map { it.fingerprint })
    }

    @Test
    fun `un archivo sigue en el tomo donde esta en el celular`() {
        val local = Library(listOf(series("Overlord", volume(2.0, file("a")))))
        val backup = Library(listOf(series("Overlord", volume(1.0, file("a", progress(40, 5))))))

        val merged = merge(local, backup).volumes.single()

        assertEquals(2.0, merged.number)
        assertEquals(0.4, merged.files.single().progress?.progression)
    }

    @Test
    fun `gana el progreso mas reciente aunque vaya menos avanzado`() {
        assertEquals(0.1, mergedProgress(local = progress(80, 5), backup = progress(10, 9)))
        assertEquals(0.8, mergedProgress(local = progress(80, 9), backup = progress(10, 5)))
    }

    @Test
    fun `con la misma fecha gana el progreso mas avanzado`() {
        assertEquals(0.8, mergedProgress(local = progress(10, 5), backup = progress(80, 5)))
        assertEquals(0.8, mergedProgress(local = progress(80, 5), backup = progress(10, 5)))
    }

    @Test
    fun `una fecha del futuro cuenta como ahora`() {
        val merged =
            merge(
                Library(looseFiles = listOf(file("a", progress(10, 5)))),
                Library(looseFiles = listOf(file("a", progress(20, 9_999))))
            )

        assertEquals(now, merged.looseFiles.single().progress?.updatedAt)
    }

    @Test
    fun `los marcadores se juntan y el repetido queda una vez`() {
        val local = Library(looseFiles = listOf(file("a", bookmarks = listOf(bookmark(10, "uno")))))
        val backup =
            Library(
                looseFiles =
                    listOf(file("a", bookmarks = listOf(bookmark(10, "otra frase"), bookmark(20))))
            )

        assertEquals(
            listOf("uno", null),
            merge(local, backup).looseFiles.single().bookmarks.map { it.label }
        )
    }

    @Test
    fun `gana el estado que cambio mas tarde`() {
        val read = status(ReadingStatus.FINISHED, changedAt = 5)
        val restarted = status(ReadingStatus.PENDING, changedAt = 9, manual = true)

        val merged = mergedVolume(read, restarted)

        assertEquals(ReadingStatus.PENDING, merged.status)
        assertTrue(merged.isStatusManual)
        assertEquals(ReadingStatus.PENDING, mergedVolume(restarted, read).status)
    }

    @Test
    fun `un estado sin fecha pierde frente a uno con fecha`() {
        val old = status(ReadingStatus.FINISHED, changedAt = null)
        val new = status(ReadingStatus.READING, changedAt = 5)

        assertEquals(ReadingStatus.READING, mergedVolume(old, new).status)
        assertEquals(ReadingStatus.READING, mergedVolume(new, old).status)
    }

    @Test
    fun `sin fechas gana el estado mas avanzado`() {
        val pending = status(ReadingStatus.PENDING, changedAt = null)
        val finished = status(ReadingStatus.FINISHED, changedAt = null)

        assertEquals(ReadingStatus.FINISHED, mergedVolume(pending, finished).status)
        assertEquals(ReadingStatus.FINISHED, mergedVolume(finished, pending).status)
    }

    @Test
    fun `el tomo muestra el ultimo archivo que se leyo`() {
        val local = volume(1.0, file("a", progress(10, 5))).copy(lastReadFile = "a")
        val backup = volume(1.0, file("b", progress(60, 9))).copy(lastReadFile = "b")

        assertEquals("b", mergedVolume(local, backup).lastReadFile)
        assertEquals("b", mergedVolume(backup, local).lastReadFile)
    }

    @Test
    fun `la portada elegida gana a la de la app y entre dos elegidas la ultima`() {
        val fromFile = LibraryCover("1.jpg", CoverSource.FILE)
        val chosen = LibraryCover("2.jpg", CoverSource.USER, at(5))
        val chosenLater = LibraryCover("3.jpg", CoverSource.USER, at(9))

        assertEquals(chosen, mergedCover(fromFile, chosen))
        assertEquals(chosen, mergedCover(chosen, fromFile))
        assertEquals(chosenLater, mergedCover(chosen, chosenLater))
        assertEquals(chosenLater, mergedCover(chosenLater, chosen))
    }

    @Test
    fun `la portada de la app se queda si ya habia y se pone si faltaba`() {
        val local = LibraryCover("1.jpg", CoverSource.CATALOG)
        val backup = LibraryCover("2.jpg", CoverSource.FILE)

        assertEquals(local, mergedCover(local, backup))
        assertEquals(backup, mergedCover(null, backup))
    }

    @Test
    fun `una portada sin su imagen no quita la que hay`() {
        val withImage = LibraryCover("1.jpg", CoverSource.FILE, path = "/1.jpg")
        val chosenWithoutImage = LibraryCover("2.jpg", CoverSource.USER, at(5))

        assertEquals(withImage, mergedCover(withImage, chosenWithoutImage))
        assertEquals(withImage, mergedCover(chosenWithoutImage, withImage))
    }

    @Test
    fun `es favorita si lo era en cualquiera de los dos`() {
        val plain = series("Overlord", volume(1.0, file("a")))
        val favorite = plain.copy(isFavorite = true)

        for ((local, backup) in listOf(plain to favorite, favorite to plain)) {
            assertTrue(
                merge(Library(listOf(local)), Library(listOf(backup))).series.single().isFavorite
            )
        }
    }

    @Test
    fun `un archivo ignorado o en revision entra en su tomo`() {
        val ignored =
            file(
                "a",
                localId = 3
            ).copy(ignored = LibraryIgnored(IgnoreReason.REMOVED_FROM_LIBRARY, at(1)))
        val local = Library(looseFiles = listOf(ignored, file("b", localId = 4)))
        val backup =
            Library(listOf(series("Overlord", volume(1.0, file("a")), volume(2.0, file("b")))))

        val merged = merge(local, backup)

        assertTrue(merged.looseFiles.isEmpty())
        val files = merged.volumes.flatMap { it.files }
        assertEquals(listOf(3L, 4L), files.map { it.localId })
        assertNull(files.first().ignored)
    }

    @Test
    fun `un archivo con tomo no lo pierde porque el respaldo lo ignore`() {
        val local = Library(listOf(series("Overlord", volume(1.0, file("a")))))
        val ignored = file("a").copy(ignored = LibraryIgnored(IgnoreReason.REPLACED, at(1)))

        assertEquals(local, merge(local, Library(looseFiles = listOf(ignored))))
    }

    @Test
    fun `un titulo conocido no se repite`() {
        val local =
            series("Makeine", volume(1.0, file("a")))
                .copy(otherTitles = listOf(LibraryTitle("Too Many", TitleType.ENGLISH)))
        val backup =
            series("Makeine", volume(1.0, file("a")))
                .copy(
                    otherTitles =
                        listOf(
                            LibraryTitle("too many", TitleType.OTHER),
                            LibraryTitle("Nuevo", TitleType.OTHER)
                        )
                )

        assertEquals(
            listOf("Too Many", "Nuevo"),
            merge(Library(listOf(local)), Library(listOf(backup)))
                .series.single().otherTitles.map { it.text }
        )
    }

    @Test
    fun `sumar dos veces lo mismo no cambia nada`() {
        val local = Library(listOf(series("Overlord", volume(1.0, file("a", progress(10, 5))))))
        val backup =
            Library(
                listOf(
                    series(
                        "Overlord",
                        volume(1.0, file("a", progress(50, 9), listOf(bookmark(5))))
                    ),
                    series("Otra", volume(null, file("b")))
                ),
                listOf(file("c", progress(30, 99_999)))
            )
        val once = merge(local, backup)

        assertFalse(once == local)
        assertEquals(once, mergeLibraries(once, backup, at(2_000)))
        assertTrue(summarizeMerge(once, merge(once, backup)).changesNothing)
    }

    @Test
    fun `el resumen cuenta lo que cambia`() {
        val local =
            Library(
                listOf(
                    series(
                        "Overlord",
                        volume(1.0, file("a", progress(10, 5)), localId = 1),
                        volume(2.0, file("b", progress(20, 9)), localId = 2),
                        localId = 1
                    )
                )
            )
        val backup =
            Library(
                listOf(
                    series(
                        "Overlord",
                        volume(1.0, file("a", progress(50, 9), listOf(bookmark(5)))),
                        volume(2.0, file("b", progress(90, 5))),
                        volume(3.0, file("c"))
                    ),
                    series("Otra", volume(1.0, file("d")), volume(2.0, file("e")))
                )
            )

        assertEquals(
            MergeSummary(
                newVolumeCount = 3,
                seriesOfNewVolumesCount = 2,
                updatedVolumeCount = 1,
                newBookmarkCount = 1,
                changesNothing = false
            ),
            summarizeMerge(local, merge(local, backup))
        )
    }

    private fun merge(local: Library, backup: Library) = mergeLibraries(local, backup, now)

    private fun mergedProgress(local: LibraryProgress, backup: LibraryProgress) = merge(
        Library(looseFiles = listOf(file("a", local))),
        Library(looseFiles = listOf(file("a", backup)))
    ).looseFiles.single().progress?.progression

    private fun mergedVolume(local: LibraryVolume, backup: LibraryVolume) = merge(
        Library(listOf(series("Overlord", local))),
        Library(listOf(series("Overlord", backup)))
    ).volumes.single()

    private fun mergedCover(local: LibraryCover?, backup: LibraryCover?) = mergedVolume(
        volume(1.0, file("a")).copy(cover = local),
        volume(1.0, file("a")).copy(cover = backup)
    ).cover

    private fun status(status: ReadingStatus, changedAt: Long?, manual: Boolean = false) =
        volume(1.0, file("a")).copy(
            status = status,
            statusChangedAt = changedAt?.let(::at),
            isStatusManual = manual
        )
}
