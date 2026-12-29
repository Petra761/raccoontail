package app.raccoontail.folders

import android.content.res.Configuration
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LightPaper
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.theme.RaccoonTailTheme

/** Cuántos libros asoman como mucho, en la pantalla y en el cajón de Ajustes. */
private const val MOST_SPINES = 9
private const val MOST_MINI_SPINES = 5

/** La cartulina de una carpeta: la cara de delante y la de atrás. */
private class CardPaper(val front: Color, val back: Color)

private val Papers =
    listOf(
        CardPaper(Color(0xFF7FA3D1), Color(0xFF5679AC)),
        CardPaper(Color(0xFF79B3A4), Color(0xFF4E8A7B)),
        CardPaper(Color(0xFFD9B766), Color(0xFFB08F41)),
        CardPaper(Color(0xFFAB97D0), Color(0xFF806BAB))
    )

/** Gris: a esta carpeta no se puede entrar. */
private val NoAccessPaper = CardPaper(Color(0xFF9AA8A4), Color(0xFF71807C))

private val SpineColors =
    listOf(
        Color(0xFF3A68A4),
        Color(0xFFB8436A),
        Color(0xFF23756D),
        Color(0xFFC98A2B),
        Color(0xFF69499A),
        Color(0xFFA8512F),
        Color(0xFF8A6415)
    )
private val SpineHeights = listOf(70, 78, 64, 82, 72, 76, 66, 80, 70)
private val MiniSpineTops = listOf(7, 3, 9, 5, 10)

/**
 * Cómo se dibuja una carpeta. Sale de la propia carpeta, para que sea igual en Ajustes y en su
 * pantalla, y no cambie al quitar otra.
 */
internal class FolderLook(folder: WatchedFolder) {
    // Los números de la base de datos empiezan en 1.
    private val turn = (folder.id - 1).mod(Papers.size)
    private val paper = if (folder.hasAccess) Papers[turn] else NoAccessPaper

    val front = paper.front
    val back = paper.back
    val hasAccess = folder.hasAccess

    /** Mientras se revisa aún no se sabe cuántos hay. */
    private val books = if (folder.lastScannedAt == null) MOST_SPINES else folder.bookCount
    val spines = books.coerceAtMost(MOST_SPINES)
    val miniSpines = if (hasAccess) books.coerceAtMost(MOST_MINI_SPINES) else 0

    fun spineColor(index: Int) = SpineColors[(index + turn * 3) % SpineColors.size]

    fun spineHeight(index: Int) = SpineHeights[(index + turn * 2) % SpineHeights.size]
}

/**
 * Una carpeta de cartulina con sus libros. Sin acceso queda gris y los libros, en su contorno.
 *
 * @param grown cuánto ha salido ya el libro que hace `index`, de 0 a 1.
 * @param label lo escrito en la etiqueta. La carpeta crece con ella.
 */
@Composable
internal fun CardFolder(
    look: FolderLook,
    modifier: Modifier = Modifier,
    grown: (index: Int) -> Float = { 1f },
    label: @Composable BoxScope.() -> Unit
) {
    val missing = LocalBookColors.current.onBackgroundSoft
    Column(modifier.fillMaxWidth()) {
        Canvas(Modifier.padding(horizontal = 4.dp).fillMaxWidth().height(92.dp)) {
            drawBack(look.back)
            clipRect { drawSpines(look, missing, grown) }
        }
        LightPaper(isSystemInDarkTheme()) { paper ->
            Box(
                Modifier
                    .fillMaxWidth()
                    .folderFront(look.front)
                    .padding(start = 14.dp, top = 14.dp, end = 14.dp, bottom = 16.dp)
                    .shadow(1.dp, RoundedCornerShape(2.dp))
                    .background(paper),
                content = label
            )
        }
    }
}

/** La cara de atrás, con su pestaña a la izquierda. */
private fun DrawScope.drawBack(color: Color) {
    val top = 44.dp.toPx()
    val tab = 24.dp.toPx()
    val round = 5.dp.toPx()
    val back =
        Path().apply {
            moveTo(0f, size.height)
            lineTo(0f, tab + round)
            quadraticTo(0f, tab, round, tab)
            lineTo(100.dp.toPx(), tab)
            lineTo(118.dp.toPx(), top)
            lineTo(size.width - round, top)
            quadraticTo(size.width, top, size.width, top + round)
            lineTo(size.width, size.height)
            close()
        }
    drawPath(back, color)
}

private fun DrawScope.drawSpines(look: FolderLook, missing: Color, grown: (Int) -> Float) {
    val gap = 2.dp.toPx()
    val left = 126.dp.toPx()
    val room = size.width - left - 20.dp.toPx()
    val width = ((room - gap * (MOST_SPINES - 1)) / MOST_SPINES).coerceIn(0f, 22.dp.toPx())
    val round = CornerRadius(2.dp.toPx())
    val shade = 2.dp.toPx()
    val dash = 2.dp.toPx()
    val outline =
        Stroke(dash, pathEffect = PathEffect.dashPathEffect(floatArrayOf(dash * 2.7f, dash * 1.7f)))
    // Sin acceso se dibujan todos: no se sabe cuántos quedan.
    repeat(if (look.hasAccess) look.spines else MOST_SPINES) { index ->
        val height = look.spineHeight(index).dp.toPx()
        val x = left + index * (width + gap)
        if (look.hasAccess) {
            val top = size.height - height * grown(index)
            // Sigue por debajo del borde: ahí lo tapa la cara de delante.
            drawRoundRect(look.spineColor(index), Offset(x, top), Size(width, height), round)
            drawRect(Color.White.copy(alpha = 0.27f), Offset(x, top), Size(shade, height))
            drawRect(
                Color.Black.copy(alpha = 0.13f),
                Offset(x + width - shade, top),
                Size(shade, height)
            )
        } else {
            val top = size.height - height
            val shape =
                Path().apply {
                    moveTo(x + dash / 2, size.height)
                    lineTo(x + dash / 2, top)
                    lineTo(x + width - dash / 2, top)
                    lineTo(x + width - dash / 2, size.height)
                }
            drawPath(shape, missing, style = outline)
        }
    }
}

/** La cara de delante, más estrecha por abajo. */
private fun Modifier.folderFront(color: Color) = drawWithCache {
    val slope = 7.dp.toPx()
    val front =
        Path().apply {
            moveTo(0f, 0f)
            lineTo(size.width, 0f)
            lineTo(size.width - slope, size.height)
            lineTo(slope, size.height)
            close()
        }
    val shade =
        Brush.verticalGradient(0f to Color.Transparent, 1f to Color.Black.copy(alpha = 0.12f))
    onDrawBehind {
        drawPath(front, color)
        drawPath(front, shade)
        drawRect(Color.White.copy(alpha = 0.4f), size = Size(size.width, 2.dp.toPx()))
    }
}

private const val MINI_WIDTH = 96f
private const val MINI_HEIGHT = 74f

/** La misma carpeta en pequeño, como asoma del cajón de Ajustes. Es un dibujo. */
@Composable
internal fun MiniFolder(look: FolderLook, modifier: Modifier = Modifier) {
    Canvas(
        modifier
            .width(MINI_WIDTH.dp)
            .aspectRatio(MINI_WIDTH / MINI_HEIGHT)
            .clearAndSetSemantics {}
    ) {
        scale(size.width / MINI_WIDTH, pivot = Offset.Zero) { drawMiniFolder(look) }
    }
}

/** En las medidas de la lámina: 96 de ancho y 74 de alto. */
private fun DrawScope.drawMiniFolder(look: FolderLook) {
    val back =
        Path().apply {
            moveTo(2f, 14f)
            quadraticTo(2f, 10f, 6f, 10f)
            lineTo(30f, 10f)
            lineTo(36f, 18f)
            lineTo(90f, 18f)
            quadraticTo(94f, 18f, 94f, 22f)
            lineTo(94f, 72f)
            lineTo(2f, 72f)
            close()
        }
    val front =
        Path().apply {
            moveTo(0f, 30f)
            lineTo(96f, 30f)
            lineTo(93f, 74f)
            lineTo(3f, 74f)
            close()
        }
    drawPath(back, look.back)
    repeat(look.miniSpines) { index ->
        drawRoundRect(
            color = look.spineColor(index),
            topLeft = Offset(38f + index * 10, MiniSpineTops[index].toFloat()),
            size = Size(8.5f, 40f),
            cornerRadius = CornerRadius(1.2f)
        )
    }
    drawPath(front, look.front)
    drawRect(Color.White.copy(alpha = 0.5f), Offset(0f, 29f), Size(96f, 2f))
    drawRoundRect(Color(0xFFFFFDF9), Offset(14f, 40f), Size(46f, 14f), CornerRadius(1.2f))
    drawRoundRect(Color(0xFF8A8F9C), Offset(19f, 45f), Size(34f, 3f), CornerRadius(1.2f))
}

/** El contorno de una carpeta por poner. Al tocarla se elige cuál. */
@Composable
internal fun FolderToAdd(text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val color = LocalBookColors.current.onBackgroundSoft
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .clip(RoundedCornerShape(4.dp))
                .clickable(role = Role.Button, onClick = onClick)
                .folderOutline(color)
                .padding(top = TabHeight)
                .heightIn(min = 84.dp)
                .padding(12.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Icon(painterResource(R.drawable.ic_add), contentDescription = null, Modifier.size(28.dp))
        Text(
            text = text,
            modifier = Modifier.weight(1f, fill = false),
            style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 22.sp),
            textAlign = TextAlign.Center
        )
    }
}

private val TabHeight = 20.dp

private fun Modifier.folderOutline(color: Color) = drawWithCache {
    val width = 2.5.dp.toPx()
    val side = width / 2
    val top = TabHeight.toPx() + side
    val tab = 112.dp.toPx()
    val round = 6.dp.toPx()
    val right = size.width - side
    val bottom = size.height - side
    val folder =
        Path().apply {
            moveTo(side, top)
            lineTo(side, side + round)
            quadraticTo(side, side, side + round, side)
            lineTo(tab - round * 2, side)
            quadraticTo(tab, side, tab, top)
            moveTo(side, top)
            lineTo(right, top)
            lineTo(right, bottom)
            lineTo(side, bottom)
            close()
        }
    val dashes = PathEffect.dashPathEffect(floatArrayOf(width * 2.7f, width * 1.7f))
    val stroke = Stroke(width, pathEffect = dashes)
    onDrawBehind { drawPath(folder, color, style = stroke) }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun CardFolderPreview() {
    RaccoonTailTheme {
        Surface {
            Column(Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
                val folder = WatchedFolder(1, "", "Light novels", true, 124, null)
                for (each in listOf(folder, folder.copy(id = 2, hasAccess = false))) {
                    CardFolder(FolderLook(each)) { Text(each.name, Modifier.padding(16.dp)) }
                    MiniFolder(FolderLook(each))
                }
                FolderToAdd("Agregar carpeta", onClick = {})
            }
        }
    }
}
