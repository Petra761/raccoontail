package app.raccoontail.shelf

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.withTransform
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.drawText
import androidx.compose.ui.text.rememberTextMeasurer
import androidx.compose.ui.unit.dp
import app.raccoontail.data.series.ShelfView
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.theme.BoardColors
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.LocalBoardColors
import app.raccoontail.design.theme.Paper
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfOrder

// Los dibujos de las opciones del estante: libritos sobre su tabla. TalkBack no los lee, porque la
// opción ya dice su nombre. Las medidas van en las unidades de cada recuadro.

private val Blue = Color(0xFF3A68A4)
private val Pink = Color(0xFFB8436A)
private val Green = Color(0xFF23756D)
private val Ochre = Color(0xFFC98A2B)

/** El recuadro de una muestra que va encima del nombre. */
private val CardBox = Size(80f, 58f)

/** El de una que va delante del nombre. */
private val ButtonBox = Size(46f, 40f)

/** Cómo se reparten los libros en cada vista. */
@Composable
internal fun ViewSample(view: ShelfView) {
    val board = LocalBoardColors.current
    val line = LocalBookColors.current.line
    CardSample {
        when (view) {
            ShelfView.BY_SERIES -> drawSeriesRows(board)
            ShelfView.GRID -> drawGrid(board, line)
            ShelfView.COVERS -> drawCovers()
            ShelfView.LIST -> drawList(line)
        }
    }
}

/** Un libro cerrado, uno con su faja y tres de lomo. */
@Composable
internal fun StatusSample(status: ReadingStatus) {
    val board = LocalBoardColors.current
    CardSample {
        when (status) {
            ReadingStatus.PENDING -> drawStandingBook(Blue)

            ReadingStatus.READING -> {
                drawStandingBook(Pink)
                drawBand(Pink)
            }

            ReadingStatus.FINISHED -> {
                drawBook(25f, 8f, 9f, 38f, Green)
                drawBook(35.5f, 8f, 9f, 38f, Ochre)
                drawBook(46f, 8f, 9f, 38f, Blue)
            }
        }
        drawBoard(board, top = 46f, left = 16f, width = 48f)
    }
}

/** Los estados de un tomo, con sus colores: cerrado, con la faja o ya de lomo. */
@Composable
internal fun VolumeStatusSample(status: ReadingStatus) {
    val board = LocalBoardColors.current
    val colors = LocalBookColors.current
    CardSample {
        when (status) {
            ReadingStatus.PENDING -> drawStandingBook(colors.mark)

            ReadingStatus.READING -> {
                drawStandingBook(colors.mark)
                drawBand(colors.main)
            }

            ReadingStatus.FINISHED -> {
                drawBook(36f, 8f, 9f, 38f, colors.mark)
                drawRect(Color.White.copy(alpha = 0.27f), Offset(36f, 8f), Size(2f, 38f))
                drawRect(Color.Black.copy(alpha = 0.2f), Offset(43f, 8f), Size(2f, 38f))
            }
        }
        drawBoard(board, top = 46f, left = 16f, width = 48f)
    }
}

/** El último leído delante, con su faja, o los libros por su letra. */
@Composable
internal fun OrderSample(order: ShelfOrder) {
    val board = LocalBoardColors.current
    val letters = letterLayouts()
    Canvas(Modifier.size(ButtonBox.width.dp, ButtonBox.height.dp)) {
        inBox(ButtonBox) {
            when (order) {
                ShelfOrder.LAST_ACTIVITY -> {
                    drawBook(4f, 8f, 13f, 22f, Pink)
                    drawRect(Paper, Offset(4f, 18f), Size(13f, 6f))
                    drawBook(20f, 12f, 8f, 18f, Blue)
                    drawBook(30f, 12f, 8f, 18f, Green)
                }

                ShelfOrder.TITLE ->
                    listOf(Blue, Ochre, Green).forEachIndexed { index, color ->
                        drawBook(5f + index * 12.5f, 8f, 11f, 22f, color)
                    }
            }
            drawBoard(board, top = 30f, left = 1f, width = 44f)
        }
        if (order == ShelfOrder.TITLE) {
            letters.forEachIndexed { index, letter ->
                val middle = Offset((10.5f + index * 12.5f).dp.toPx(), 19.5f.dp.toPx())
                drawText(
                    textLayoutResult = letter,
                    topLeft =
                        middle - Offset(letter.size.width / 2f, letter.size.height / 2f)
                )
            }
        }
    }
}

/** "A", "B" y "C", ya medidas. No crecen con la letra del sistema: son parte del dibujo. */
@Composable
private fun letterLayouts() = with(rememberTextMeasurer()) {
    val density = LocalDensity.current
    remember(this, density) {
        val size = with(density) { 9.dp.toSp() }
        val style = TextStyle(color = Color.White, fontFamily = DisplayFont, fontSize = size)
        listOf("A", "B", "C").map { measure(it, style) }
    }
}

@Composable
private fun CardSample(draw: DrawScope.() -> Unit) =
    Canvas(Modifier.fillMaxWidth().height(CardBox.height.dp)) { inBox(CardBox, draw) }

/** Dibuja en las unidades de [box], centrado y tan grande como quepa. */
private fun DrawScope.inBox(box: Size, draw: DrawScope.() -> Unit) {
    val scale = minOf(size.width / box.width, size.height / box.height)
    withTransform({
        translate((size.width - box.width * scale) / 2, (size.height - box.height * scale) / 2)
        scale(scale, scale, pivot = Offset.Zero)
    }, draw)
}

private fun DrawScope.drawSeriesRows(board: BoardColors) {
    drawBook(10f, 8f, 4f, 16f, Blue)
    drawBook(15f, 8f, 4f, 16f, Green)
    listOf(Pink, Ochre, Blue).forEachIndexed { index, color ->
        drawBook(21f + index * 13f, 8f, 11f, 16f, color)
    }
    drawBoard(board, top = 24f)
    listOf(Ochre, Green, Blue).forEachIndexed { index, color ->
        drawBook(10f + index * 13f, 33f, 11f, 16f, color)
    }
    drawBoard(board, top = 49f)
}

private fun DrawScope.drawGrid(board: BoardColors, line: Color) {
    listOf(Pink, Ochre, Blue).forEachIndexed { index, color ->
        val left = 9f + index * 22f
        drawBook(left, 8f, 18f, 26f, color)
        drawTextLine(left, 44f, 18f, line)
        drawTextLine(left, 49f, 11f, line)
    }
    drawBoard(board, top = 34f)
}

private fun DrawScope.drawCovers() {
    listOf(Pink, Ochre, Blue, Green, Blue, Pink).forEachIndexed { index, color ->
        drawBook(13f + index % 3 * 18.5f, 4f + index / 3 * 26f, 17f, 24.5f, color)
    }
}

private fun DrawScope.drawList(line: Color) {
    listOf(Pink to 40f, Ochre to 32f, Blue to 44f).forEachIndexed { index, (color, title) ->
        val top = 5f + index * 17f
        drawBook(10f, top, 9f, 13.5f, color)
        drawTextLine(24f, top + 3f, title, line)
        drawTextLine(24f, top + 8f, 20f, line)
    }
}

private fun DrawScope.drawStandingBook(color: Color) {
    drawBook(28f, 8f, 25f, 38f, color)
    drawRect(Color.Black.copy(alpha = 0.2f), Offset(28f, 8f), Size(3f, 38f))
}

/** La faja del libro de [drawStandingBook]. */
private fun DrawScope.drawBand(line: Color) {
    drawBook(28f, 28f, 25f, 11f, Paper)
    drawRect(line, Offset(28f, 30f), Size(25f, 1.2f))
    drawRect(line, Offset(28f, 36f), Size(25f, 1.2f))
}

private fun DrawScope.drawBook(left: Float, top: Float, width: Float, height: Float, color: Color) =
    drawRoundRect(color, Offset(left, top), Size(width, height), CornerRadius(1.2f))

private fun DrawScope.drawTextLine(left: Float, top: Float, width: Float, color: Color) =
    drawRoundRect(color, Offset(left, top), Size(width, 2.5f), CornerRadius(1.2f))

private fun DrawScope.drawBoard(
    colors: BoardColors,
    top: Float,
    left: Float = 6f,
    width: Float = 68f
) {
    drawRect(colors.top, Offset(left, top), Size(width, 3f))
    drawRect(colors.edge, Offset(left, top + 3f), Size(width, 1.8f))
}
