package app.raccoontail.review

import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasScrollToNodeAction
import androidx.compose.ui.test.hasText
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithContentDescription
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollToNode
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.LookupState
import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.UnreadableReason
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@Config(qualifiers = "es-w392dp-h850dp")
@RunWith(RobolectricTestRunner::class)
class ReviewContentTest {
    @get:Rule
    val compose = createComposeRule()

    private val boxes = ReviewBoxes()
    private val approved = mutableListOf<Long>()
    private val used = mutableListOf<ReviewEntry>()
    private val edited = mutableListOf<List<Long>>()
    private val haru =
        ReviewEntry.SeriesGroup("Haru", null, listOf(book(1, 1.0), book(2, 2.0), book(3, null)))
    private val winter = ReviewEntry.SeriesGroup("Cuaderno de invierno", null, listOf(book(4)))

    @Test
    fun `los botones de una caja que se va no responden`() {
        show(winter)
        compose.mainClock.autoAdvance = false

        compose.runOnIdle {
            boxes.expect(winter, BoxMove.JUMP)
            boxes.update(emptyList())
        }
        advanceFrames(3)

        compose.onNodeWithText("Aprobar").assertIsNotEnabled().performClick()
        assertEquals(emptyList<Long>(), approved)

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        compose.onNodeWithText("Aprobar").assertDoesNotExist()
        compose.onNodeWithText("Todo revisado").assertIsDisplayed()
    }

    @Test
    fun `con deshacer a mitad de la animacion la caja vuelve a responder`() {
        show(winter)
        compose.mainClock.autoAdvance = false
        compose.runOnIdle {
            boxes.expect(winter, BoxMove.JUMP)
            boxes.update(emptyList())
        }
        advanceFrames(10)

        compose.runOnIdle { boxes.update(listOf(winter)) }
        compose.mainClock.autoAdvance = true
        compose.waitForIdle()

        compose.onNodeWithText("Cuaderno de invierno").assertIsDisplayed()
        compose.onNodeWithText("Aprobar").performClick()
        assertEquals(listOf(4L), approved)
    }

    @Test
    fun `aprobar los listos deja fuera lo que hay que comprobar`() {
        show(haru, winter)

        compose.onNodeWithText("Aprobar 2").assertIsDisplayed()
        compose.onNodeWithText("Aprobar 3 listos").performClick()

        assertEquals(listOf(1L, 2L, 4L), approved)
    }

    @Test
    fun `cada caja dice que le pasa a su libro`() {
        val file = ShelfFile(9, "9", "faro_04.epub", "es", false, null, null, 0)
        show(
            ReviewEntry.SeriesGroup(
                "x91k",
                null,
                listOf(book(5).copy(lookup = LookupState.WAITING))
            ),
            ReviewEntry.SameVolume(
                book(6, 4.0).copy(language = "es"),
                "El faro",
                ShelfVolume(1, 4.0, listOf(file)),
                file
            ),
            ReviewEntry.Suggestion(1, "tejado_ln", "Crónicas del tejado", 3),
            ReviewEntry.ExactCopy(book(7), "minami_02.epub"),
            ReviewEntry.Unreadable(book(8), UnreadableReason.DRM)
        )

        compose.onNodeWithText("Espera conexión").assertIsDisplayed()
        for (text in listOf(
            "El faro · tomo 4 · Español",
            "¿Es «Crónicas del tejado»?",
            "Copia exacta de minami_02.epub",
            "No se puede abrir"
        )) {
            scrollTo(text)
            compose.onNodeWithText(text).assertIsDisplayed()
        }
    }

    @Test
    fun `el tomo que falta se completa con el archivo nuevo`() {
        val file = ShelfFile(9, "9", "faro_04.epub", "es", true, 0.6, null, 0)
        val entry =
            ReviewEntry.SameVolume(
                book(6, 4.0),
                "El faro",
                ShelfVolume(1, 4.0, listOf(file)),
                file
            )
        show(entry)

        compose.onNodeWithText("Es el tomo que te falta, pero otro archivo.").assertExists()
        compose.onNodeWithText("faltaba: faro_04.epub").assertExists()
        compose.onNodeWithText("Reemplazar").assertDoesNotExist()
        compose.onNodeWithText("Usar este").performClick()
        compose.onNodeWithText("Es otro libro").performClick()

        assertEquals(listOf(entry), used)
        assertEquals(listOf(listOf(6L)), edited)
    }

    @Test
    fun `la lista de tomos marca el que no tiene numero`() = volumes()

    @Test
    @Config(fontScale = 2f)
    fun `con la letra grande la lista de tomos dice lo mismo`() = volumes()

    @Test
    fun `la lista de tomos espera a que salten antes de cerrarse`() {
        var isFinished by mutableStateOf(false)
        var closed = false
        compose.setContent {
            RaccoonTailTheme {
                ReviewGroupContent(
                    group = haru.takeUnless { isFinished },
                    snackbar = SnackbarHostState(),
                    onBack = {},
                    onBookClick = {},
                    onEdit = {},
                    onIdentify = {},
                    onApprove = { isFinished = true },
                    isFinished = isFinished,
                    onFinish = { closed = true }
                )
            }
        }
        compose.mainClock.autoAdvance = false

        compose.onNodeWithText("Aprobar 2").performClick()
        advanceFrames(5)
        assertEquals(false, closed)
        compose.onNodeWithText("Tomo 1").assertExists()

        compose.mainClock.autoAdvance = true
        compose.waitForIdle()
        assertEquals(true, closed)
    }

    private fun volumes() {
        compose.setContent {
            RaccoonTailTheme {
                ReviewGroupContent(
                    group = haru,
                    snackbar = SnackbarHostState(),
                    onBack = {},
                    onBookClick = {},
                    onEdit = { edited += it },
                    onIdentify = {},
                    onApprove = { approved += it.map(PendingBook::fileId) }
                )
            }
        }

        compose.onNodeWithText("Tomo 1").assertExists()
        compose.onNodeWithText("Aprobar 2").performClick()
        assertEquals(listOf(1L, 2L), approved)

        scrollTo("Sin número de tomo · comprobar")
        compose.onNodeWithContentDescription("Corregir 3.epub", substring = true).performClick()
        assertEquals(listOf(listOf(3L)), edited)
    }

    private fun advanceFrames(count: Int) = repeat(count) {
        compose.mainClock.advanceTimeByFrame()
        compose.waitForIdle()
    }

    private fun scrollTo(text: String) {
        compose.onNode(hasScrollToNodeAction()).performScrollToNode(hasText(text))
    }

    private fun show(vararg entries: ReviewEntry) {
        boxes.update(entries.toList())
        compose.setContent {
            RaccoonTailTheme {
                ReviewContent(
                    boxes = boxes,
                    progress = null,
                    replacing = false,
                    isLookingUp = false,
                    snackbar = SnackbarHostState(),
                    onBack = {},
                    actions =
                        ReviewActions(
                            onApprove = { approved += it.map(PendingBook::fileId) },
                            onEdit = { edited += it },
                            onUseForMissing = { used += it }
                        )
                )
            }
        }
    }

    private fun book(id: Long, number: Double? = 1.0) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "$id.epub",
        title = "Libro",
        volumeNumber = number,
        kind = SeriesKind.LIGHT_NOVEL,
        needsCheck = number == null
    )
}
