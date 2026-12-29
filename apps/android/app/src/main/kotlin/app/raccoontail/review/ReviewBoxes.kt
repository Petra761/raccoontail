package app.raccoontail.review

import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.raccoontail.domain.ReviewEntry

/** Con muchas cajas a la vez, desde aquí se van todas juntas. */
private const val MOST_IN_TURN = 5

/** Una caja de la lista de revisión, con lo que tiene dentro. */
@Stable
class ReviewBox internal constructor(val id: Long, entry: ReviewEntry) {
    /** Mientras los libros se mueven es lo que había antes. */
    var entry: ReviewEntry by mutableStateOf(entry)
        internal set

    /** Lo que se está moviendo, o `null` si está quieta. */
    var motion: BoxMotion? by mutableStateOf(null)
        internal set

    val canBeTouched: Boolean get() = motion == null || motion?.move == BoxMove.RETURN

    internal val isLeaving: Boolean get() = !canBeTouched
}

/**
 * Las cajas que se ven en la revisión.
 *
 * Los datos cambian al momento, pero una caja aprobada se queda en la lista hasta que sus libros
 * han salido. Si mientras tanto se toca "Deshacer", vuelve a estar completa.
 */
class ReviewBoxes {
    /** Es `null` mientras se leen los libros. */
    var shown: List<ReviewBox>? by mutableStateOf(null)
        private set

    private var nextId = 0L

    /** Lo que se acaba de tocar: cómo se irá cada cosa cuando cambien los datos. */
    private val expected = mutableMapOf<String, BoxMove>()

    /** Lo que se ha ido. Si vuelve es porque se deshizo. */
    private val departed = mutableSetOf<String>()

    fun expect(fileIds: List<Long>, move: BoxMove) {
        fileIds.forEach { expected[fileKey(it)] = move }
    }

    fun expect(entry: ReviewEntry, move: BoxMove) {
        entry.keys.forEach { expected[it] = move }
    }

    /** Al final no se pudo hacer. */
    fun forget(entry: ReviewEntry) {
        expected -= entry.keys
    }

    fun update(entries: List<ReviewEntry>) {
        val before = shown.orEmpty()
        val unmatched = before.toMutableList()
        val turns = Turns()
        val now =
            entries.mapTo(mutableListOf()) { entry ->
                val keys = entry.keys
                val box = unmatched.find { box -> box.entry.keys.any { it in keys } }
                if (box == null) {
                    ReviewBox(nextId++, entry).also { it.returnIfUndone(entry, reopens = true) }
                } else {
                    unmatched -= box
                    box.also { it.change(entry, turns) }
                }
            }
        for (box in unmatched) {
            val move = box.entry.keys.firstNotNullOfOrNull { expected[it] }
            if (move != null) box.start(move, box.entry.keys, next = null, turns)
        }
        // Las que se van siguen detrás de la que tenían delante.
        for (box in unmatched.filter { it.isLeaving }) {
            val previous = before.take(before.indexOf(box)).lastOrNull { it in now }
            now.add(now.indexOf(previous) + 1, box)
        }
        shown = now
    }

    /** Lo de [box] ya terminó de moverse. */
    fun finish(box: ReviewBox) {
        val motion = box.motion ?: return
        val next = motion.next
        box.motion = null
        when {
            motion.move == BoxMove.RETURN -> Unit
            next == null -> shown = shown?.minus(box)
            else -> box.entry = next
        }
    }

    /** Se deja de ver la pantalla: nada se queda a medias. */
    fun settle() {
        shown.orEmpty().filter { it.motion != null }.forEach(::finish)
        expected.clear()
        departed.clear()
    }

    private fun ReviewBox.change(newEntry: ReviewEntry, turns: Turns) {
        val newKeys = newEntry.keys
        val gone = entry.keys - newKeys
        val move = gone.firstNotNullOfOrNull { expected[it] }
        when {
            // Sus otros libros siguen saliendo: esto es lo que quedará.
            isLeaving && newKeys.none { it in departed } -> motion?.next = newEntry

            // Los que se iban vuelven a estar: se deshizo.
            isLeaving -> {
                departed -= newKeys
                entry = newEntry
                motion = BoxMotion(BoxMove.RETURN, newEntry.fileIds)
            }

            move != null -> start(move, gone, newEntry, turns)

            // Se acaba de tocar: no cambia de aspecto justo antes de irse.
            newKeys.any { it in expected } -> Unit

            else -> {
                entry = newEntry
                returnIfUndone(newEntry)
            }
        }
    }

    private fun ReviewBox.start(
        move: BoxMove,
        gone: Set<String>,
        next: ReviewEntry?,
        turns: Turns
    ) {
        expected -= gone
        departed += gone
        val books = entry.fileIds.filterTo(mutableSetOf()) { fileKey(it) in gone }
        motion = BoxMotion(move, books, next, turns.take())
    }

    private fun ReviewBox.returnIfUndone(entry: ReviewEntry, reopens: Boolean = false) {
        val back = entry.keys intersect departed
        if (back.isEmpty()) return
        departed -= back
        motion = BoxMotion(BoxMove.RETURN, entry.fileIds, reopens = reopens)
    }

    /** Las cajas se van una detrás de otra. */
    private class Turns {
        private var next = 0

        fun take() = next.also { if (next < MOST_IN_TURN) next++ }
    }
}

private fun fileKey(fileId: Long) = "file-$fileId"

/** Los archivos nuevos de una caja. */
internal val ReviewEntry.fileIds: Set<Long>
    get() =
        when (this) {
            is ReviewEntry.SeriesGroup -> books.mapTo(mutableSetOf()) { it.fileId }
            is ReviewEntry.SameVolume -> setOf(book.fileId)
            is ReviewEntry.ExactCopy -> setOf(book.fileId)
            is ReviewEntry.Unreadable -> setOf(book.fileId)
            is ReviewEntry.Suggestion -> emptySet()
        }

/** Con qué se reconoce una caja aunque cambien su título o sus libros. */
private val ReviewEntry.keys: Set<String>
    get() =
        if (this is ReviewEntry.Suggestion) {
            setOf("series-$seriesId")
        } else {
            fileIds.mapTo(mutableSetOf(), ::fileKey)
        }
