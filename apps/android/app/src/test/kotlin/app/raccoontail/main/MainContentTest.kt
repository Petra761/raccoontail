package app.raccoontail.main

import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.folders.ScanProgress
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Instant
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertEquals
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class MainContentTest {
    @Test
    fun `mientras carga no muestra nada`() {
        assertEquals(MainContent.Loading, content(folders = null))
    }

    @Test
    fun `mientras se recupera un respaldo no parece la primera vez`() {
        assertEquals(MainContent.Loading, content(folders = emptyList(), shelf = null))
    }

    @Test
    fun `lo recuperado se ve sin carpetas y pide elegirlas`() {
        assertEquals(
            MainContent.Library(missingVolumeCount = 42),
            content(folders = emptyList(), shelf = ShelfCount(volumes = 42, missing = 42))
        )
    }

    @Test
    fun `la primera revision no tapa un estante con tomos`() {
        val shelf = ShelfCount(volumes = 42, missing = 42)

        assertEquals(
            MainContent.Library(),
            content(listOf(folder(scanned = false)), shelf)
        )
        // Una carpeta sin libros tampoco.
        assertEquals(MainContent.Library(), content(listOf(folder()), shelf))
    }

    @Test
    fun `sin carpetas pide elegir una`() {
        assertEquals(MainContent.NoFolders, content(folders = emptyList()))
    }

    @Test
    fun `en la primera revision dice por donde va`() {
        val folders = listOf(folder(scanned = false, books = 40))

        assertEquals(
            MainContent.FirstScan("Novelas", done = 40, total = 124),
            content(folders, progress = ScanProgress.Checking("Novelas", 40, 124))
        )
        // Todavía no se sabe cuántos hay.
        assertEquals(
            MainContent.FirstScan("Novelas", done = 0, total = 0),
            content(folders, progress = ScanProgress.Idle)
        )
    }

    @Test
    fun `si no hay EPUB lo dice y nombra la carpeta`() {
        assertEquals(MainContent.NoBooks("Novelas"), content(listOf(folder())))
        assertEquals(
            MainContent.NoBooks(folderName = null),
            content(listOf(folder(), folder(name = "Otra")))
        )
    }

    @Test
    fun `al elegir otra carpeta vuelve a mostrar el avance`() {
        assertEquals(
            MainContent.FirstScan("Otra", done = 0, total = 0),
            content(listOf(folder(), folder(name = "Otra", scanned = false)))
        )
    }

    @Test
    fun `con libros muestra la biblioteca aunque se revise una carpeta nueva`() {
        assertEquals(
            MainContent.Library(newBookCount = 3, folderWithoutAccess = null),
            content(
                listOf(folder(books = 3), folder(name = "Otra", scanned = false)),
                newBookCount = 3,
                progress = ScanProgress.Listing("Otra")
            )
        )
    }

    @Test
    fun `con libros nuevos el aviso habla de ellos aunque haya sugerencias`() {
        val library = MainContent.Library(newBookCount = 3, suggestionCount = 2)

        assertEquals(ReviewNotice.NewBooks(3), library.reviewNotice)
    }

    @Test
    fun `sin libros nuevos el aviso anuncia las sugerencias`() {
        val content = content(listOf(folder(books = 5)), suggestionCount = 2)

        assertEquals(
            ReviewNotice.Suggestions(2),
            (content as MainContent.Library).reviewNotice
        )
    }

    @Test
    fun `sin nada por revisar no hay aviso`() {
        assertEquals(null, MainContent.Library().reviewNotice)
    }

    @Test
    fun `una carpeta sin acceso no se confunde con una carpeta sin EPUB`() {
        assertEquals(
            MainContent.Library(newBookCount = 0, folderWithoutAccess = "Novelas"),
            content(listOf(folder(access = false)))
        )
        assertEquals(
            MainContent.Library(newBookCount = 0, folderWithoutAccess = "Novelas"),
            content(listOf(folder(access = false, scanned = false)))
        )
    }

    @Test
    fun `una revision de menos de un segundo no se ve`() = runTest {
        val shown =
            flow {
                emit(FIRST_SCAN)
                delay(900.milliseconds)
                emit(LIBRARY)
            }.withoutFlicker(testTimeSource).toList()

        assertEquals(listOf(LIBRARY), shown)
    }

    @Test
    fun `una revision larga aparece al segundo aunque el avance cambie todo el rato`() = runTest {
        val shown = mutableListOf<Pair<Long, MainContent>>()
        flow {
            repeat(11) {
                emit(FIRST_SCAN.copy(done = it))
                delay(100.milliseconds)
            }
            emit(LIBRARY)
        }.withoutFlicker(testTimeSource).collect { shown += testScheduler.currentTime to it }

        // Aparece al segundo y se queda al menos medio, aunque acabe antes.
        assertEquals(1_000L, shown.first().first)
        assertEquals(1_500L to LIBRARY, shown.last())
    }

    private fun content(
        folders: List<WatchedFolder>?,
        shelf: ShelfCount? = ShelfCount(),
        newBookCount: Int = 0,
        suggestionCount: Int = 0,
        progress: ScanProgress = ScanProgress.Idle
    ) = mainContent(folders, shelf, newBookCount, suggestionCount, progress)

    private fun folder(
        name: String = "Novelas",
        access: Boolean = true,
        books: Int = 0,
        scanned: Boolean = true
    ) = WatchedFolder(
        id = name.hashCode().toLong(),
        treeUri = "content://$name",
        name = name,
        hasAccess = access,
        bookCount = books,
        lastScannedAt = if (scanned) Instant.fromEpochSeconds(1) else null
    )

    private companion object {
        val FIRST_SCAN = MainContent.FirstScan("Novelas", done = 0, total = 124)
        val LIBRARY = MainContent.Library(newBookCount = 1, folderWithoutAccess = null)
    }
}
