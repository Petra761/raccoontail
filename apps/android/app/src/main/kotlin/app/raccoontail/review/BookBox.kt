package app.raccoontail.review

import android.content.res.Configuration
import androidx.compose.animation.core.EaseInOut
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.design.ButtonRow
import app.raccoontail.design.LightPaper
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.flight.part

// Las medidas de la caja, en dp. El ancho es el de un celular corriente: en otro, se estira por
// donde está el frente.

/** Lo que se ve de los libros hasta el borde de delante de la caja. */
private const val FRONT_TOP = 132f

/** Lo que sube el costado: la caja se ve un poco desde arriba. */
private const val DEPTH = 26f

private const val DRAWN_WIDTH = 357f
private const val FRONT_LEFT = 10f
private const val FRONT_RIGHT = 300f
private const val BACK_LEFT = 52f
private const val BACK_RIGHT = 342f

/** Lo que tarda la solapa de delante en empezar a cerrarse, de 0 a 1. */
private const val FRONT_LID_FROM = 0.26f
private const val SIDE_LIDS_TO = 0.74f

/** Dónde empiezan los libros, desde la izquierda de la caja. */
internal val BooksStart = 34.dp

/** Lo que no pueden ocupar a la derecha: es el costado. */
internal val BooksEnd = 15.dp

/** El cartón. Es cartón también en oscuro, solo que con menos luz. */
private class Cardboard(
    val front: Color,
    val side: Color,
    val flap: Color,
    val inside: Color,
    val edge: Color
)

private val LightCardboard =
    Cardboard(
        front = Color(0xFFDCB47C),
        side = Color(0xFFB88A52),
        flap = Color(0xFFEBCD9E),
        inside = Color(0xFF5F4527),
        edge = Color(0xFF99703C)
    )
private val DarkCardboard =
    Cardboard(
        front = Color(0xFFB48A55),
        side = Color(0xFF8A6538),
        flap = Color(0xFFC9A06A),
        inside = Color(0xFF2C1F12),
        edge = Color(0xFF6E4F2A)
    )

/**
 * Una caja de cartón abierta, vista un poco desde arriba.
 *
 * @param books asoman por la abertura. Van desde [BooksStart] y miden más que el hueco: lo que
 *   sobra queda dentro.
 * @param label lo escrito en la etiqueta. La caja crece con ella.
 * @param lid cuánto se ha cerrado, de 0 a 1.
 */
@Composable
fun BookBox(
    books: @Composable BoxScope.() -> Unit,
    modifier: Modifier = Modifier,
    lid: () -> Float = { 0f },
    label: @Composable ColumnScope.() -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val cardboard = if (isDark) DarkCardboard else LightCardboard
    Column(modifier.fillMaxWidth().cardboardBox(cardboard, lid)) {
        Box(
            modifier = Modifier.fillMaxWidth().height(FRONT_TOP.dp).hiddenBelow(),
            content = books
        )
        LightPaper(isDark) { paper ->
            Column(
                modifier =
                    Modifier
                        .padding(start = 24.dp, top = 43.dp, end = 71.dp, bottom = 16.dp)
                        .fillMaxWidth()
                        .shadow(1.dp, RoundedCornerShape(2.dp))
                        .background(paper),
                content = label
            )
        }
    }
}

/** Una caja con sus botones, que van fuera del cartón. */
@Composable
internal fun BookBoxWithButtons(
    books: @Composable BoxScope.() -> Unit,
    label: @Composable ColumnScope.() -> Unit,
    modifier: Modifier = Modifier,
    lid: () -> Float = { 0f },
    buttons: @Composable () -> Unit
) {
    Column(modifier) {
        BookBox(books, lid = lid, label = label)
        ButtonRow(Modifier.padding(start = 10.dp, top = 14.dp, end = 10.dp), buttons)
    }
}

/** Lo que baja del borde está dentro de la caja. Por arriba y por los lados sí puede salirse. */
private fun Modifier.hiddenBelow() = drawWithContent {
    val outside = 400.dp.toPx()
    clipRect(left = -outside, top = -outside, right = size.width + outside, bottom = size.height) {
        this@drawWithContent.drawContent()
    }
}

/** Dibuja la caja alrededor del contenido: unas partes quedan detrás de los libros y otras no. */
private fun Modifier.cardboardBox(colors: Cardboard, lid: () -> Float) = drawWithCache {
    val shape = BoxShape(size, density)
    val inside = shape.path(10f to 132f, 300f to 132f, 342f to 106f, 52f to 106f)
    val side =
        shape.path(
            300f to 132f,
            342f to 106f,
            342f to shape.height - DEPTH,
            300f to shape.height
        )
    val shadows =
        List(SHADOWS) { index ->
            val grown = index * 3f
            shape.path(
                (6f - grown) to shape.height + 1 + grown,
                (24f - grown) to shape.height - 12 - grown,
                (350f + grown) to shape.height - 18 - grown,
                (318f + grown) to shape.height + 3 + grown
            )
        }
    val arrows = shape.arrows()
    val front =
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.13f),
            1f to Color.Transparent,
            startY = shape.y(FRONT_TOP),
            endY = shape.y(FRONT_TOP + 52)
        )
    val sideShade =
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.13f),
            1f to Color.Transparent,
            startX = shape.x(FRONT_RIGHT),
            endX = shape.x(BACK_RIGHT)
        )
    val edge = Stroke(1.dp.toPx(), join = StrokeJoin.Round)
    val arrowLine = Stroke(2.2.dp.toPx(), cap = StrokeCap.Round, join = StrokeJoin.Round)

    fun DrawScope.piece(path: Path, color: Color) {
        drawPath(path, color)
        drawPath(path, colors.edge, style = edge)
    }

    val flaps = Flaps(shape, lid())
    onDrawWithContent {
        shadows.forEach { drawPath(it, Color.Black.copy(alpha = 0.09f)) }
        piece(flaps.back, colors.side)
        piece(inside, colors.inside)
        piece(flaps.left, colors.flap)
        val topLeft = Offset(shape.x(FRONT_LEFT), shape.y(FRONT_TOP))
        val frontSize =
            Size(shape.x(FRONT_RIGHT) - topLeft.x, size.height - topLeft.y)
        drawRect(colors.front, topLeft, frontSize)
        drawRect(front, topLeft, frontSize)
        drawRect(colors.edge, topLeft, frontSize, style = edge)
        drawContent()
        piece(side, colors.side)
        drawPath(side, sideShade)
        drawPath(arrows, colors.inside, style = arrowLine, alpha = 0.8f)
        piece(flaps.right, colors.front)
        piece(flaps.front, colors.flap)
    }
}

private const val SHADOWS = 3

/** Pasa las medidas de la lámina a la pantalla. */
private class BoxShape(size: Size, private val density: Float) {
    /** Lo que sobra o falta a lo ancho. */
    private val extra = size.width / density - DRAWN_WIDTH

    /** El alto, en dp. */
    val height = size.height / density

    fun x(value: Float) = (if (value >= FRONT_RIGHT) value + extra else value) * density

    fun y(value: Float) = value * density

    fun point(corner: Pair<Float, Float>) = Offset(x(corner.first), y(corner.second))

    fun path(vararg corners: Pair<Float, Float>) = polygon(corners.map(::point))

    /** "Este lado hacia arriba", inclinado como el costado. */
    fun arrows() = Path().apply {
        val left = 308f
        val top = height - 34 - 26

        fun at(x: Float, y: Float): Offset {
            val leaning = y - SKEW * (x - 13)
            return point(left + x to top + leaning)
        }

        fun line(points: List<Offset>) {
            moveTo(points[0].x, points[0].y)
            points.drop(1).forEach { lineTo(it.x, it.y) }
        }
        line(listOf(at(7f, 21f), at(7f, 6f)))
        line(listOf(at(3f, 10f), at(7f, 5f), at(11f, 10f)))
        line(listOf(at(19f, 21f), at(19f, 6f)))
        line(listOf(at(15f, 10f), at(19f, 5f), at(23f, 10f)))
        line(listOf(at(2f, 24.5f), at(24f, 24.5f)))
    }
}

/** Lo que sube el costado por cada dp hacia la derecha. */
private const val SKEW = DEPTH / (BACK_RIGHT - FRONT_RIGHT)

private fun polygon(corners: List<Offset>) = Path().apply {
    moveTo(corners[0].x, corners[0].y)
    corners.drop(1).forEach { lineTo(it.x, it.y) }
    close()
}

/** Las cuatro solapas, entre abiertas y dobladas hacia dentro. */
private class Flaps(private val shape: BoxShape, lid: Float) {
    private val sides = EaseInOut.transform(part(lid, 0f, SIDE_LIDS_TO))
    private val last = EaseInOut.transform(part(lid, FRONT_LID_FROM, 1f))

    private val frontLeft = FRONT_LEFT to FRONT_TOP
    private val frontRight = FRONT_RIGHT to FRONT_TOP
    private val backLeft = BACK_LEFT to FRONT_TOP - DEPTH
    private val backRight = BACK_RIGHT to FRONT_TOP - DEPTH

    val back = flap(sides, backLeft, backRight, 352f to 76f, 64f to 76f)
    val left = flap(sides, frontLeft, backLeft, 28f to 92f, -12f to 120f)
    val right = flap(sides, frontRight, backRight, 357f to 126f, 317f to 155f)

    /** Es la que tapa la abertura. */
    val front =
        flap(last, frontLeft, frontRight, 309f to 163f, 1f to 163f, backRight, backLeft)

    /** Doblada por el borde que va de [start] a [end]. */
    private fun flap(
        closed: Float,
        start: Pair<Float, Float>,
        end: Pair<Float, Float>,
        openEnd: Pair<Float, Float>,
        openStart: Pair<Float, Float>,
        closedEnd: Pair<Float, Float> = end,
        closedStart: Pair<Float, Float> = start
    ) = polygon(
        listOf(
            shape.point(start),
            shape.point(end),
            lerp(shape.point(openEnd), shape.point(closedEnd), closed),
            lerp(shape.point(openStart), shape.point(closedStart), closed)
        )
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BookBoxPreview() {
    RaccoonTailTheme {
        Surface {
            BookBoxWithButtons(
                books = {},
                label = {
                    Text("Serie de ejemplo", Modifier.padding(14.dp), style = WorkTitleStyle)
                },
                modifier = Modifier.padding(18.dp)
            ) {
                PaperButton("Ver tomos", {}, isSmall = true)
                ObiButton("Aprobar", {}, isSmall = true)
            }
        }
    }
}
