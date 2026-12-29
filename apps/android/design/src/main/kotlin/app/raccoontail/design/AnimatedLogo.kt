package app.raccoontail.design

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeJoin
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.vector.PathNode
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.raccoontail.design.theme.PageBack
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TintaCover
import app.raccoontail.design.theme.TintaDarkCover
import app.raccoontail.design.theme.TintaDarkInk
import app.raccoontail.design.theme.TintaDarkSpine
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.design.theme.TintaSpine
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.BookPalette
import kotlin.math.abs

// El logo animado del kit de marca (docs/brand/), dibujado por la app.
//
// La cola tiene varias posturas guardadas en res/values/logo_paths.xml, que
// genera el script de la marca. Para cada instante se dibuja un punto intermedio
// entre dos posturas, sobre una curva que tiene en cuenta también la anterior y
// la siguiente: así la cola no cambia de velocidad de golpe en cada postura.
//
// Los tiempos y las rayitas son los mismos que en
// docs/brand/tools/logo_animation.py: si cambian allá, hay que cambiarlos aquí.

/** Cuadros que hay desde el logo quieto (0) hasta la cola del otro lado (24). */
private const val LAST_FRAME = 24f

/** Lo que tarda la cola en ir; en volver tarda lo mismo. */
private const val ONE_WAY_MILLIS = 1500

// El recuadro que se ve del dibujo, en las unidades de los trazados. Deja
// espacio arriba para la cola en vertical, que sube más que en el logo quieto.
private const val VIEW_LEFT = 469f
private const val VIEW_TOP = 228f
private const val VIEW_WIDTH = 3059f
private const val VIEW_HEIGHT = 2900f

/** Grosor del trazo que forma el borde de la cola en oscuro; la mitad queda tapada. */
private const val TAIL_OUTLINE_STROKE = 64f

/**
 * Logo de RaccoonTail con la cola en movimiento, para las esperas de pantalla
 * completa. Con [animated] en `false` se ve el logo quieto.
 *
 * Es decorativo: quien lo use debe poner al lado un texto que diga qué se espera.
 * El alto sale solo a partir del ancho.
 *
 * @param palette los colores de la obra que se espera, para que el libro del logo vaya con ella;
 *   `null` deja los de la marca.
 */
@Composable
fun AnimatedLogo(
    modifier: Modifier = Modifier,
    palette: BookPalette? = null,
    animated: Boolean = systemAnimationsEnabled(),
    darkTheme: Boolean = isSystemInDarkTheme()
) {
    val brand = if (darkTheme) DarkLogoColors else LightLogoColors
    val colors = remember(palette, brand) { palette?.let(brand::withBook) ?: brand }
    if (animated) {
        val transition = rememberInfiniteTransition(label = "logo")
        val frame by transition.animateFloat(
            initialValue = 0f,
            targetValue = LAST_FRAME,
            // Reverse: al llegar al final vuelve por el mismo camino.
            animationSpec = infiniteRepeatable(
                tween(ONE_WAY_MILLIS, easing = LinearEasing),
                RepeatMode.Reverse
            ),
            label = "frame"
        )
        // Se pasa como función para que cada cuadro solo repita el dibujo y no
        // vuelva a armar la pantalla.
        LogoFrame(frame = { frame }, colors = colors, modifier = modifier)
    } else {
        LogoFrame(frame = { 0f }, colors = colors, modifier = modifier)
    }
}

/** Dibuja el logo en un cuadro de la animación, de atrás hacia adelante. */
@Composable
private fun LogoFrame(frame: () -> Float, colors: LogoColors, modifier: Modifier = Modifier) {
    val pagesBack =
        listOf(logoPath(R.string.logo_page_back_left), logoPath(R.string.logo_page_back_right))
    val pagesFront =
        listOf(logoPath(R.string.logo_page_front_left), logoPath(R.string.logo_page_front_right))
    val covers = listOf(logoPath(R.string.logo_cover_left), logoPath(R.string.logo_cover_right))
    val spine = logoPath(R.string.logo_spine)
    val markTop = logoPath(R.string.logo_mark_top)
    val markBottom = logoPath(R.string.logo_mark_bottom)

    val tail = tailShape(R.array.logo_tail_poses)
    val tailRings = tailShape(R.array.logo_tail_rings_poses)
    val tailStripes = tailShape(R.array.logo_tail_stripes_poses)

    Canvas(modifier.aspectRatio(VIEW_WIDTH / VIEW_HEIGHT)) {
        val now = frame()
        val scale = size.width / VIEW_WIDTH
        withTransform({
            scale(scale, scale, pivot = Offset.Zero)
            translate(-VIEW_LEFT, -VIEW_TOP)
        }) {
            pagesBack.forEach { drawPath(it, PageBack) }
            if (colors.tailOutline != null) {
                val outline = Stroke(width = TAIL_OUTLINE_STROKE, join = StrokeJoin.Round)
                drawPath(tail.at(now), colors.tailOutline, style = outline)
            }
            drawPath(tailRings.at(now), Paper)
            drawPath(tailStripes.at(now), colors.tail)
            pagesFront.forEach { drawPath(it, Paper) }
            covers.forEach { drawPath(it, colors.cover) }
            drawPath(spine, colors.spine)
            drawMark(markTop, MarkTopTip, MarkTopMoments.at(now), colors.cover)
            drawMark(markBottom, MarkBottomTip, MarkBottomMoments.at(now), colors.cover)
        }
    }
}

/** Cuánto más oscuro es el lomo que las tapas. */
private const val SPINE_SHADE = 0.28f

private class LogoColors(
    val cover: Color,
    val spine: Color,
    val tail: Color,
    val tailOutline: Color?
) {
    /** Las tapas toman el color de la obra que se distingue del fondo; el lomo, el mismo más oscuro. */
    fun withBook(palette: BookPalette): LogoColors {
        val cover = rgb(palette.mark)
        return LogoColors(cover, lerp(cover, Color.Black, SPINE_SHADE), tail, tailOutline)
    }
}

private val LightLogoColors =
    LogoColors(cover = TintaCover, spine = TintaSpine, tail = TintaInk, tailOutline = null)

private val DarkLogoColors =
    LogoColors(
        cover = TintaDarkCover,
        spine = TintaDarkSpine,
        tail = TintaDarkInk,
        tailOutline = Paper
    )

// --- Cola ---

/** Una pieza de la cola con todas sus posturas, repartidas por igual en el recorrido. */
private class TailShape(poses: List<String>) {
    // Los pasos del trazado (mover, curva, cerrar) son iguales en todas las
    // posturas: solo cambian los números, así que se guardan aparte.
    private val steps: List<PathNode> = PathParser().parsePathString(poses.first()).toNodes()
    private val numbers: List<FloatArray> =
        poses.map { pose -> PathParser().parsePathString(pose).toNodes().toNumbers() }

    // Se reutilizan en cada cuadro para no crear objetos nuevos 60 veces por segundo.
    private val current = FloatArray(numbers.first().size)
    private val path = Path()

    init {
        require(
            numbers.all {
                it.size == current.size
            }
        ) { "Las posturas de la cola no tienen los mismos pasos" }
    }

    fun at(frame: Float): Path {
        val last = numbers.lastIndex
        val position = frame / LAST_FRAME * last
        val index = position.toInt().coerceIn(0, last - 1)
        // Antes de la primera y después de la última, la cola vuelve sobre sus pasos.
        val before = numbers[abs(index - 1)]
        val start = numbers[index]
        val end = numbers[index + 1]
        val after = numbers[last - abs(last - index - 2)]
        for (i in current.indices) {
            current[i] = curve(before[i], start[i], end[i], after[i], t = position - index)
        }
        path.setNumbers(steps, current)
        return path
    }
}

/**
 * El valor en [t] (de 0 a 1) entre [start] y [end], según de dónde venía y hacia
 * dónde sigue. Es la curva de Catmull-Rom, la misma de logo_animation.py.
 */
private fun curve(before: Float, start: Float, end: Float, after: Float, t: Float): Float {
    val speedStart = (end - before) / 2
    val speedEnd = (after - start) / 2
    return start +
        speedStart * t +
        (3 * (end - start) - 2 * speedStart - speedEnd) * t * t +
        (2 * (start - end) + speedStart + speedEnd) * t * t * t
}

/** Todos los números de un trazado, en orden. Las posturas solo usan mover, curva y cerrar. */
private fun List<PathNode>.toNumbers(): FloatArray = flatMap { step ->
    when (step) {
        is PathNode.MoveTo -> listOf(step.x, step.y)
        is PathNode.CurveTo -> listOf(step.x1, step.y1, step.x2, step.y2, step.x3, step.y3)
        is PathNode.Close -> emptyList()
        else -> error("Paso inesperado en una postura de la cola: $step")
    }
}.toFloatArray()

/** Rehace este trazado con los mismos pasos de [steps] y otros números. */
private fun Path.setNumbers(steps: List<PathNode>, numbers: FloatArray) {
    rewind()
    var i = 0
    for (step in steps) {
        when (step) {
            is PathNode.MoveTo -> {
                moveTo(numbers[i], numbers[i + 1])
                i += 2
            }

            is PathNode.CurveTo -> {
                cubicTo(
                    numbers[i],
                    numbers[i + 1],
                    numbers[i + 2],
                    numbers[i + 3],
                    numbers[i + 4],
                    numbers[i + 5]
                )
                i += 6
            }

            else -> close()
        }
    }
}

// --- Rayitas de curiosidad ---

/** Cómo está una rayita en un cuadro: su opacidad, su tamaño y cuánto se alejó. */
private class MarkMoment(
    val frame: Float,
    val alpha: Float,
    val size: Float,
    val shift: Offset = Offset.Zero
)

/** La punta interior de cada rayita: crecen y se encogen desde ahí. */
private val MarkTopTip = Offset(3052f, 1375f)
private val MarkBottomTip = Offset(3140f, 1475f)

// Cada rayita se apaga y vuelve a salir disparada desde su punta.
private val MarkTopMoments =
    listOf(
        MarkMoment(0f, alpha = 1f, size = 1f),
        MarkMoment(7f, alpha = 1f, size = 1f),
        MarkMoment(10.5f, alpha = 0f, size = 1f),
        MarkMoment(10.6f, alpha = 0f, size = 0.3f),
        MarkMoment(11.5f, alpha = 1f, size = 0.4f),
        MarkMoment(17f, alpha = 1f, size = 1f),
        MarkMoment(19f, alpha = 1f, size = 1.05f),
        MarkMoment(22f, alpha = 1f, size = 1f),
        MarkMoment(LAST_FRAME, alpha = 1f, size = 1f)
    )
private val MarkBottomMoments =
    listOf(
        MarkMoment(0f, alpha = 1f, size = 1f),
        MarkMoment(8f, alpha = 1f, size = 1f),
        MarkMoment(12f, alpha = 0.8f, size = 1f, shift = Offset(75f, -35f)),
        MarkMoment(14.9f, alpha = 0f, size = 1f, shift = Offset(80f, -37f)),
        MarkMoment(15f, alpha = 0f, size = 0.1f),
        MarkMoment(16f, alpha = 1f, size = 0.25f),
        MarkMoment(20f, alpha = 1f, size = 0.75f),
        MarkMoment(LAST_FRAME, alpha = 1f, size = 1f)
    )

/** El estado de la rayita en [frame], entre el momento anterior y el siguiente. */
private fun List<MarkMoment>.at(frame: Float): MarkMoment {
    val next = indexOfFirst { it.frame >= frame }.coerceAtLeast(1)
    val from = this[next - 1]
    val to = this[next]
    val fraction = (frame - from.frame) / (to.frame - from.frame)
    return MarkMoment(
        frame = frame,
        alpha = lerp(from.alpha, to.alpha, fraction),
        size = lerp(from.size, to.size, fraction),
        shift =
            Offset(
                x = lerp(from.shift.x, to.shift.x, fraction),
                y = lerp(from.shift.y, to.shift.y, fraction)
            )
    )
}

private fun DrawScope.drawMark(path: Path, tip: Offset, moment: MarkMoment, color: Color) {
    withTransform({
        translate(moment.shift.x, moment.shift.y)
        scale(moment.size, moment.size, pivot = tip)
    }) {
        drawPath(path, color, alpha = moment.alpha)
    }
}

// --- Lectura de los trazados ---

@Composable
private fun logoPath(id: Int): Path {
    val data = stringResource(id)
    return remember(data) { PathParser().parsePathString(data).toPath() }
}

@Composable
private fun tailShape(id: Int): TailShape {
    val poses = stringArrayResource(id)
    return remember(id) { TailShape(poses.toList()) }
}

// --- Vistas previas ---

@Preview
@Composable
private fun AnimatedLogoLightPreview() {
    RaccoonTailTheme(darkTheme = false) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnimatedLogo(Modifier.width(240.dp), darkTheme = false)
        }
    }
}

@Preview
@Composable
private fun AnimatedLogoDarkPreview() {
    RaccoonTailTheme(darkTheme = true) {
        Surface(color = MaterialTheme.colorScheme.background) {
            AnimatedLogo(Modifier.width(240.dp), darkTheme = true)
        }
    }
}
