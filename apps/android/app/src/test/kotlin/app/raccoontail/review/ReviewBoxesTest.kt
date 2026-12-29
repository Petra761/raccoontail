package app.raccoontail.review

import app.raccoontail.domain.PendingBook
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfVolume
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Test

class ReviewBoxesTest {
    private val boxes = ReviewBoxes()
    private val haru = group("Haru", 1, 2, 3)
    private val winter = group("Invierno", 4)
    private val copy = ReviewEntry.ExactCopy(book(5), "minami.epub")

    @Test
    fun `la caja aprobada se queda en su sitio hasta que termina de irse`() {
        boxes.update(listOf(haru, winter, copy))

        boxes.expect(winter, BoxMove.JUMP)
        boxes.update(listOf(haru, copy))

        assertEquals(listOf(haru, winter, copy), boxes.entries())
        val leaving = boxes.shown!![1]
        assertEquals(BoxMove.JUMP, leaving.motion?.move)
        assertEquals(false, leaving.canBeTouched)

        boxes.finish(leaving)
        assertEquals(listOf(haru, copy), boxes.entries())
    }

    @Test
    fun `deshacer a mitad de la animacion la devuelve completa`() {
        boxes.update(listOf(haru, winter))
        val before = boxes.shown!!.last()
        boxes.expect(winter, BoxMove.JUMP)
        boxes.update(listOf(haru))

        boxes.update(listOf(haru, winter))

        val after = boxes.shown!!.last()
        assertSame(before, after)
        assertEquals(listOf(haru, winter), boxes.entries())
        assertEquals(BoxMove.RETURN, after.motion?.move)
        assertEquals(true, after.canBeTouched)
    }

    @Test
    fun `deshacer cuando ya se fue trae los libros de vuelta`() {
        boxes.update(listOf(haru, winter))
        boxes.expect(winter, BoxMove.JUMP)
        boxes.update(listOf(haru))
        boxes.finish(boxes.shown!!.last())

        boxes.update(listOf(haru, winter))

        val motion = boxes.shown!!.last().motion!!
        assertEquals(BoxMove.RETURN, motion.move)
        // Su sitio de la lista se abre antes de que caigan los libros.
        assertEquals(1f, motion.shrunk(elapsed = 0f))
        assertEquals(0f, motion.shrunk(elapsed = 180f))
        assertEquals(0f, motion.bookProgress(index = 0, elapsed = 180f))
    }

    @Test
    fun `si queda algun libro saltan los demas y la caja sigue`() {
        val rest = group("Haru", 3)
        boxes.update(listOf(haru))
        val box = boxes.shown!!.single()
        boxes.expect(haru.books.take(2).map { it.fileId }, BoxMove.JUMP)
        boxes.update(listOf(rest))

        assertEquals(listOf(haru), boxes.entries())
        assertEquals(setOf(1L, 2L), box.motion?.books)
        assertEquals(false, box.motion?.leavesList)

        boxes.finish(box)
        assertEquals(listOf(rest), boxes.entries())
        assertSame(box, boxes.shown!!.single())
        assertNull(box.motion)
    }

    @Test
    fun `lo que queda puede cambiar mientras los demas saltan`() {
        val rest = group("Haru", 3)
        boxes.update(listOf(haru))
        boxes.expect(listOf(1, 2), BoxMove.JUMP)
        boxes.update(listOf(rest))

        // El estante se entera un momento después de que la serie ya existe.
        boxes.update(listOf(rest.copy(seriesId = 8)))

        val box = boxes.shown!!.single()
        assertEquals(BoxMove.JUMP, box.motion?.move)
        boxes.finish(box)
        assertEquals(listOf(rest.copy(seriesId = 8)), boxes.entries())
    }

    @Test
    fun `lo que cambia por otra causa se pone al momento`() {
        val renamed = haru.copy(title = "Haru's Night Library")
        boxes.update(listOf(haru, winter))

        boxes.update(listOf(renamed))

        assertEquals(listOf(renamed), boxes.entries())
        assertNull(boxes.shown!!.single().motion)
    }

    @Test
    fun `al salir de la pantalla no queda nada a medias`() {
        boxes.update(listOf(haru, winter))
        boxes.expect(haru, BoxMove.JUMP)
        boxes.update(listOf(winter))

        boxes.settle()

        assertEquals(listOf(winter), boxes.entries())
    }

    @Test
    fun `si no se pudo reemplazar la caja sigue como estaba`() {
        val file = ShelfFile(9, "9", "faro.epub", "es", false, null, null, 0)
        val same =
            ReviewEntry.SameVolume(book(7), "El faro", ShelfVolume(1, 4.0, listOf(file)), file)
        boxes.update(listOf(same))
        boxes.expect(same, BoxMove.SWAP)

        boxes.forget(same)
        val changed = same.copy(seriesTitle = "El faro de las seis")
        boxes.update(listOf(changed))

        assertEquals(listOf(changed), boxes.entries())
    }

    @Test
    fun `los libros saltan uno tras otro y despues se cierra la caja`() {
        val motion = BoxMotion(BoxMove.JUMP, setOf(1, 2, 3), next = null)

        assertEquals(0f, motion.bookProgress(index = 1, elapsed = 35f))
        assertEquals(1f, motion.bookProgress(index = 0, elapsed = 420f))
        assertEquals(0f, motion.lid(elapsed = 400f))
        assertEquals(1f, motion.lid(elapsed = motion.duration - 240f))
        assertEquals(0f, motion.shrunk(elapsed = motion.duration - 240f))
        assertEquals(1f, motion.shrunk(motion.duration.toFloat()))
    }

    private fun ReviewBoxes.entries() = shown?.map { it.entry }

    private fun group(title: String, vararg ids: Long) =
        ReviewEntry.SeriesGroup(title, null, ids.map(::book))

    private fun book(id: Long) = PendingBook(
        fileId = id,
        uri = "$id",
        fileName = "$id.epub",
        title = "Libro",
        volumeNumber = id.toDouble(),
        kind = SeriesKind.LIGHT_NOVEL
    )
}
