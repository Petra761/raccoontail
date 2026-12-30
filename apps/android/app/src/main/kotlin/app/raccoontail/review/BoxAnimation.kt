package app.raccoontail.review

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.EaseIn
import androidx.compose.animation.core.EaseInOut
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.GraphicsLayerScope
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.layout
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.raccoontail.domain.ReviewEntry
import app.raccoontail.flight.part
import kotlin.math.roundToInt

/** Lo que pasa con los libros de una caja. */
enum class BoxMove {
    /** Saltan fuera: van al estante. */
    JUMP,

    /** El nuevo salta y el que ya estaba cae dentro. */
    SWAP,

    /** Caen dentro: se ignoran. */
    DROP,

    /** No se mueven: solo se cierra la caja. */
    CLOSE,

    /** Vuelven a la caja desde arriba, al deshacer. */
    RETURN
}

private const val JUMP_MILLIS = 420
private const val JUMP_TURN = 35
private const val DROP_MILLIS = 200
private const val RETURN_MILLIS = 300
private const val RETURN_TURN = 30
private const val REOPEN_MILLIS = 180
private const val BOX_TURN = 90

/** Las solapas de los lados tardan 200 y la de delante empieza 70 después. */
private const val LID_MILLIS = 270
private const val SHRINK_MILLIS = 240

private val Jumping = CubicBezierEasing(0.4f, 0f, 0.5f, 1f)

/** Se pasa un poco y vuelve, como algo que se deja caer. */
private val Landing = CubicBezierEasing(0.3f, 0f, 0.4f, 1.2f)

/**
 * Lo que se mueve en una caja, de principio a fin. Todo sale de [elapsed], los milisegundos que
 * lleva: así no se puede desacompasar.
 *
 * @property books los archivos que se van. Los demás se quedan quietos.
 * @property next lo que queda en la caja, o `null` si también se va ella.
 * @param turn cuántas cajas se van antes que esta.
 * @param reopens al deshacer, si su sitio de la lista ya se había cerrado.
 */
class BoxMotion(
    val move: BoxMove,
    val books: Set<Long>,
    next: ReviewEntry? = null,
    turn: Int = 0,
    private val reopens: Boolean = false
) {
    val elapsed = Animatable(0f)

    var next: ReviewEntry? = next
        internal set

    /** La caja se cierra y su sitio de la lista desaparece. */
    val leavesList = move != BoxMove.RETURN && next == null

    /** Al volver, antes de que caigan los libros se abre el sitio de la caja. */
    private val start = if (reopens) REOPEN_MILLIS else turn * BOX_TURN
    private val count = books.size.coerceIn(1, MOST_BOOKS)

    /** Cuándo empieza a cerrarse la caja: con los libros ya casi fuera. */
    private val lidStart =
        start +
            when (move) {
                BoxMove.JUMP, BoxMove.SWAP -> 300 + JUMP_TURN * count
                BoxMove.DROP -> 180
                BoxMove.CLOSE, BoxMove.RETURN -> 0
            }

    val duration: Int =
        when {
            move == BoxMove.RETURN -> start + RETURN_MILLIS + RETURN_TURN * (count - 1)
            leavesList -> lidStart + LID_MILLIS + SHRINK_MILLIS
            else -> start + JUMP_MILLIS + JUMP_TURN * (count - 1)
        }

    suspend fun run() {
        elapsed.animateTo(duration.toFloat(), tween(duration, easing = LinearEasing))
    }

    /** Por dónde va el libro que hace [index], de 0 a 1. */
    fun bookProgress(index: Int, elapsed: Float): Float = when (move) {
        BoxMove.JUMP, BoxMove.SWAP -> fraction(elapsed, start + index * JUMP_TURN, JUMP_MILLIS)
        BoxMove.DROP -> fraction(elapsed, start, DROP_MILLIS)
        BoxMove.RETURN -> fraction(elapsed, start + index * RETURN_TURN, RETURN_MILLIS)
        BoxMove.CLOSE -> 0f
    }

    /** Cuánto se ha cerrado la caja. */
    fun lid(elapsed: Float): Float = if (leavesList) fraction(elapsed, lidStart, LID_MILLIS) else 0f

    /** Cuánto se ha encogido su sitio en la lista: se cierra al irse y se abre al volver. */
    fun shrunk(elapsed: Float): Float = when {
        leavesList -> fraction(elapsed, lidStart + LID_MILLIS, SHRINK_MILLIS)
        reopens -> 1 - fraction(elapsed, 0, REOPEN_MILLIS)
        else -> 0f
    }

    private fun fraction(elapsed: Float, from: Int, millis: Int) =
        part(elapsed, from.toFloat(), (from + millis).toFloat())
}

/** Un libro de la caja. */
internal class BoxedBook(
    /** Su archivo, o `null` si ya estaba en el estante. */
    val fileId: Long?,
    /** Qué lugar ocupa, de atrás adelante. */
    val index: Int
)

/** Salta, cae o vuelve según lo que pase en [box]. */
internal fun Modifier.movesWith(box: ReviewBox?, book: BoxedBook): Modifier = if (box == null) {
    this
} else {
    graphicsLayer {
        val motion = box.motion ?: return@graphicsLayer
        val progress = motion.bookProgress(book.index, motion.elapsed.value)
        val isOld = book.fileId == null
        when (motion.move) {
            BoxMove.JUMP -> {
                val goes = motion.next == null || book.fileId in motion.books
                if (goes) jump(progress, book.index)
            }

            BoxMove.SWAP ->
                if (isOld) {
                    translationY = 140.dp.toPx() * dropped(motion)
                } else {
                    jump(progress, book.index)
                }

            BoxMove.DROP -> translationY = 140.dp.toPx() * EaseIn.transform(progress)

            BoxMove.RETURN -> {
                translationY = -160.dp.toPx() * (1 - Landing.transform(progress))
                alpha = progress
            }

            BoxMove.CLOSE -> Unit
        }
    }
}

private fun dropped(motion: BoxMotion) =
    EaseIn.transform(part(motion.elapsed.value, 0f, DROP_MILLIS.toFloat()))

/** Se agacha un poco, salta y se desvanece en lo alto. */
internal fun GraphicsLayerScope.jump(progress: Float, index: Int) {
    val moved = Jumping.transform(progress)
    val height =
        when {
            moved < 0.2f -> lerp(0f, 12f, part(moved, 0f, 0.2f))
            moved < 0.8f -> lerp(12f, -150f, part(moved, 0.2f, 0.8f))
            else -> lerp(-150f, -190f, part(moved, 0.8f, 1f))
        }
    translationY = height.dp.toPx()
    rotationZ = (if (index % 2 == 0) -4f else 4f) * part(moved, 0.2f, 0.8f)
    alpha = 1 - part(moved, 0.8f, 1f)
}

/** El sitio de la caja en la lista se cierra cuando ella ya se ha cerrado. */
internal fun Modifier.shrinksWith(box: ReviewBox): Modifier {
    fun shrunk() = box.motion?.let { EaseInOut.transform(it.shrunk(it.elapsed.value)) } ?: 0f
    return layout { measurable, constraints ->
        val placeable = measurable.measure(constraints)
        layout(placeable.width, (placeable.height * (1 - shrunk())).roundToInt()) {
            placeable.place(0, 0)
        }
    }.graphicsLayer { alpha = 1 - shrunk() }
}
