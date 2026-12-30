package app.raccoontail.design

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.PageBack
import app.raccoontail.design.theme.Paper

/** De qué avisa una [NoticeObi]. */
enum class NoticeKind {
    /** Libros por revisar o que esperan sus archivos. */
    BOOKS,

    /** Una carpeta que ya no se puede leer. */
    NO_ACCESS
}

/** El recuadro de los dibujos, en sus propias unidades. */
private val PictureBox = Size(78f, 46f)

/**
 * Aviso dentro de una pantalla: una faja de lado a lado con un dibujo que asoma por arriba.
 * Tocarlo lleva a donde se resuelve.
 */
@Composable
fun NoticeObi(kind: NoticeKind, text: String, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalBookColors.current
    val band =
        when (kind) {
            NoticeKind.BOOKS ->
                Modifier.obi(colors.paper, MaterialTheme.colorScheme.tertiary)

            NoticeKind.NO_ACCESS -> Modifier.obi(Danger, Color.White.copy(alpha = 0.6f))
        }
    val textColor = if (kind == NoticeKind.NO_ACCESS) Color.White else colors.onPaper
    Box(modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Row(
            modifier =
                Modifier
                    .padding(top = 10.dp)
                    .fillMaxWidth()
                    .then(band)
                    .heightIn(min = 56.dp)
                    .padding(start = 116.dp, top = 12.dp, end = 12.dp, bottom = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                modifier = Modifier.weight(1f),
                color = textColor,
                style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp)
            )
            Icon(
                painter = painterResource(R.drawable.design_ic_chevron),
                contentDescription = null,
                tint = textColor
            )
        }
        val folder = remember { FolderPicture() }
        Canvas(
            Modifier
                .align(Alignment.BottomStart)
                .padding(start = 16.dp, bottom = 5.dp)
                .size(width = 88.dp, height = 52.dp)
        ) {
            scale(size.width / PictureBox.width, pivot = Offset(0f, size.height)) {
                when (kind) {
                    NoticeKind.BOOKS -> drawPile()
                    NoticeKind.NO_ACCESS -> with(folder) { draw() }
                }
            }
        }
    }
}

/** Un libro tumbado de la pila. */
private class LyingBook(val left: Float, val top: Float, val width: Float, val cover: Color)

private val Pile =
    listOf(
        LyingBook(left = 6f, top = 33f, width = 66f, cover = Color(0xFF23756D)),
        LyingBook(left = 2f, top = 21f, width = 64f, cover = Color(0xFFC98A2B)),
        LyingBook(left = 10f, top = 9f, width = 58f, cover = Color(0xFFB8436A))
    )

private fun DrawScope.drawPile() {
    val bottom = size.height - PictureBox.height
    for (book in Pile) {
        val top = bottom + book.top
        drawRoundRect(
            color = book.cover,
            topLeft = Offset(book.left, top),
            size = Size(book.width, 12f),
            cornerRadius = CornerRadius(1.2f)
        )
        // Las hojas, a la derecha, y los filetes del lomo, a la izquierda.
        drawRect(Paper, Offset(book.left + book.width - 7f, top + 1.5f), Size(7f, 9f))
        for (x in listOf(8f, 13f)) {
            drawRect(Color.White.copy(alpha = 0.53f), Offset(book.left + x, top), Size(2f, 12f))
        }
    }
}

/** Una carpeta abierta y tachada. */
private class FolderPicture {
    private val back = path("M12 44V10q0-3 3-3h14l6 6h27q3 0 3 3v28z")
    private val front = path("M12 44l7-24h54l-8 24z")
    private val cross = path("M36 27l12 12M48 27L36 39")

    fun DrawScope.draw() {
        drawContext.transform.translate(0f, size.height - PictureBox.height)
        drawPath(back, Paper)
        drawPath(front, PageBack)
        drawPath(front, Danger, style = Stroke(1.5f))
        drawPath(cross, Danger, style = Stroke(3.5f, cap = StrokeCap.Round))
    }

    private fun path(data: String): Path = PathParser().parsePathString(data).toPath()
}

@PiecePreviews
@Composable
private fun NoticeObiPreview() = PiecePreview {
    NoticeObi(NoticeKind.BOOKS, "3 libros nuevos para revisar", onClick = {})
    NoticeObi(NoticeKind.NO_ACCESS, "No se puede leer la carpeta «Novelas»", onClick = {})
}
