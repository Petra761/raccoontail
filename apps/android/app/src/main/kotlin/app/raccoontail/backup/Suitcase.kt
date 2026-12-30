package app.raccoontail.backup

import android.content.res.Configuration
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.flight.part

/** La maleta en las medidas de la lámina. */
private const val WIDTH = 256f
private const val HEIGHT = 190f

private val BookHeights = listOf(70, 82, 64, 78, 86, 68, 80, 72, 84, 66, 76)
private val BookColors =
    listOf(
        Color(0xFF3A68A4),
        Color(0xFFB8436A),
        Color(0xFF23756D),
        Color(0xFFC98A2B),
        Color(0xFF69499A),
        Color(0xFFA8512F),
        Color(0xFF8A6415)
    )

/** Lo que tarda un libro en entrar o salir, y en seguirle el siguiente. */
private const val BOOK_MILLIS = 360
private const val BOOK_TURN = 60
private val AllMillis = BOOK_MILLIS + BOOK_TURN * (BookHeights.size - 1)

/** De qué altura caen los libros, y hasta dónde suben al salir. */
private const val FALL = 70f

private val Falling = CubicBezierEasing(0.3f, 0f, 0.4f, 1f)

/** Cuánto de la maleta está lleno. Los libros entran y salen de uno en uno. */
internal class SuitcaseBooks(isFull: Boolean) {
    private val elapsed = Animatable(if (isFull) AllMillis.toFloat() else 0f)

    /** Dónde está el libro que hace [index]: en 1 está dentro. */
    fun inside(index: Int): Float {
        val start = BOOK_TURN * index.toFloat()
        return Falling.transform(part(elapsed.value, start, start + BOOK_MILLIS))
    }

    fun filled(): Float = part(elapsed.value, 0f, AllMillis.toFloat())

    suspend fun show(isFull: Boolean) {
        elapsed.snapTo(if (isFull) AllMillis.toFloat() else 0f)
    }

    /** Los libros entran. */
    suspend fun pack() {
        elapsed.snapTo(0f)
        elapsed.animateTo(AllMillis.toFloat(), tween(AllMillis, easing = LinearEasing))
    }

    /** Los libros salen. */
    suspend fun unpack() {
        elapsed.snapTo(AllMillis.toFloat())
        elapsed.animateTo(0f, tween(AllMillis, easing = LinearEasing))
    }
}

/** El cuero. Es cuero también en oscuro, solo que con menos luz. */
private class Leather(
    val front: Color,
    val lid: Color,
    val straps: Color,
    val lining: Color,
    val brass: Color
)

private val LightLeather =
    Leather(
        front = Color(0xFFB5764A),
        lid = Color(0xFF94592F),
        straps = Color(0xFF6F3F1F),
        lining = Color(0xFFE8CFAE),
        brass = Color(0xFFD0A44C)
    )
private val DarkLeather =
    Leather(
        front = Color(0xFF7F5233),
        lid = Color(0xFF663F25),
        straps = Color(0xFF4A2C18),
        lining = Color(0xFF8D755A),
        brass = Color(0xFFA8843F)
    )

/**
 * La maleta del respaldo: es lo que se lleva la biblioteca a otro celular. Sin respaldos solo
 * tiene los huecos de los libros. Es un dibujo: TalkBack no lo lee.
 */
@Composable
internal fun Suitcase(books: SuitcaseBooks, modifier: Modifier = Modifier) {
    val leather = if (isSystemInDarkTheme()) DarkLeather else LightLeather
    val shapes = remember { SuitcaseShapes() }
    Canvas(modifier.aspectRatio(WIDTH / HEIGHT).clearAndSetSemantics {}) {
        scale(size.width / WIDTH, pivot = Offset.Zero) {
            with(shapes) {
                drawLid(leather, books.filled())
                BookHeights.forEachIndexed { index, height ->
                    drawBook(index, height.toFloat(), books.inside(index))
                }
                drawFront(leather)
            }
        }
    }
}

/** La maleta llena o vacía, quieta. */
@Composable
internal fun Suitcase(isFull: Boolean, modifier: Modifier = Modifier) =
    Suitcase(remember(isFull) { SuitcaseBooks(isFull) }, modifier)

private class SuitcaseShapes {
    private val lid = path("M22 14q0-10 10-10h192q10 0 10 10v94H22z")
    private val lining = path("M31 20q0-7 7-7h180q7 0 7 7v88H31z")
    private val front =
        path("M12 104h232q6 0 6 6v68q0 10-10 10H16q-10 0-10-10v-68q0-6 6-6z")
    private val light = path("M6 110q0-6 6-6h232q6 0 6 6v4H6z")
    private val corners =
        path("M6 166v12q0 10 10 10h18q-22-4-28-22zM250 166v12q0 10-10 10h-18q22-4 28-22z")
    private val straps = path("M52 104h16v84H52zM188 104h16v84h-16z")
    private val buckles = path("M50 122h20v16H50zM186 122h20v16h-20z")
    private val handle = path("M104 122q0-9 9-9h30q9 0 9 9")

    fun DrawScope.drawLid(leather: Leather, filled: Float) {
        drawPath(lid, leather.lid)
        drawPath(lining, lerp(leather.straps, leather.lining, filled))
    }

    fun DrawScope.drawFront(leather: Leather) {
        drawPath(front, leather.front)
        drawPath(light, Color.White.copy(alpha = 0.2f))
        drawPath(corners, leather.straps)
        drawPath(straps, leather.straps)
        drawPath(buckles, leather.brass, style = Stroke(4f))
        drawPath(handle, leather.straps, style = Stroke(7f, cap = StrokeCap.Round))
        for (left in listOf(98f, 146f)) {
            drawRoundRect(leather.brass, Offset(left, 119f), Size(12f, 8f), CornerRadius(2f))
        }
        // El pespunte.
        drawLine(
            color = Color.White.copy(alpha = 0.2f),
            start = Offset(12f, 181f),
            end = Offset(244f, 181f),
            strokeWidth = 1.5f,
            pathEffect = PathEffect.dashPathEffect(floatArrayOf(6f, 4f))
        )
    }

    fun DrawScope.drawBook(index: Int, height: Float, inside: Float) {
        val left = 33 + index * 17.4f
        if (inside < 1f) drawSpot(left, height * 0.78f, alpha = 0.6f * (1 - inside))
        if (inside == 0f) return
        val top = 112 - height - FALL * (1 - inside)
        // El último trecho ya se ve del todo.
        val alpha = (inside * 1.6f).coerceAtMost(1f)
        drawRoundRect(
            color = BookColors[index * 3 % BookColors.size],
            topLeft = Offset(left, top),
            size = Size(15.4f, height),
            cornerRadius = CornerRadius(1.5f),
            alpha = alpha
        )
        val edge = Size(2f, height)
        drawRect(Color.White.copy(alpha = 0.27f * alpha), Offset(left + 1.5f, top), edge)
        drawRect(Color.Black.copy(alpha = 0.2f * alpha), Offset(left + 13.4f, top), edge)
    }

    private fun DrawScope.drawSpot(left: Float, height: Float, alpha: Float) {
        val spot =
            Path().apply {
                moveTo(left, 108f)
                lineTo(left, 108 - height)
                lineTo(left + 14, 108 - height)
                lineTo(left + 14, 108f)
            }
        val dashes = Stroke(2f, pathEffect = PathEffect.dashPathEffect(floatArrayOf(5f, 4f)))
        drawPath(spot, Color.White, alpha, dashes)
    }

    private fun path(data: String): Path = PathParser().parsePathString(data).toPath()
}

@Preview(name = "Claro")
@Preview(name = "Oscuro", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SuitcasePreview() {
    RaccoonTailTheme {
        Surface {
            Column(Modifier.padding(16.dp)) {
                Suitcase(isFull = false, Modifier.width(250.dp))
                Suitcase(isFull = true, Modifier.width(250.dp))
            }
        }
    }
}
