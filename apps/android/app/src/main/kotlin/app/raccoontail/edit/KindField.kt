package app.raccoontail.edit

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.OptionCard
import app.raccoontail.design.OptionRows
import app.raccoontail.design.theme.LocalBoardColors
import app.raccoontail.design.theme.Paper
import app.raccoontail.domain.OpeningSide
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.openingSide
import app.raccoontail.ui.kindName

/** El manga llega después: por ahora solo se abren EPUB. */
private val Kinds = listOf(SeriesKind.LIGHT_NOVEL, SeriesKind.OTHER)

/** Qué tipo de libro es. Cada uno enseña hacia qué lado se abre. */
@Composable
internal fun KindField(chosen: SeriesKind, onChoose: (SeriesKind) -> Unit) {
    val name = stringResource(R.string.edit_kind)
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        FieldLabel(name)
        OptionRows(name, Kinds, chosen) { kind, itemModifier, bandOffset ->
            OptionCard(
                label = kindName(kind),
                selected = kind == chosen,
                onClick = { onChoose(kind) },
                modifier = itemModifier,
                bandOffset = bandOffset
            ) { OpenBookPicture(openingSide(kind)) }
        }
    }
}

/** El nombre de un campo que ya lo dice a TalkBack por su cuenta. */
@Composable
internal fun FieldLabel(text: String, modifier: Modifier = Modifier) = Text(
    text = text,
    modifier = modifier.clearAndSetSemantics {},
    color = LocalBookColors.current.onBackgroundSoft,
    style = LabelStyle
)

/** Un libro con la tapa abierta por el lado de su lomo. */
@Composable
private fun OpenBookPicture(side: OpeningSide) {
    val board = LocalBoardColors.current
    val isRight = side == OpeningSide.RIGHT_SPINE
    Canvas(Modifier.padding(vertical = 4.dp).size(width = 80.dp, height = 54.dp)) {
        scale(size.width / PICTURE_WIDTH, pivot = Offset.Zero) {
            drawPage()
            drawOpenCover(isRight)
            drawRect(board.top, Offset(6f, 46f), Size(68f, 3f))
            drawRect(board.edge, Offset(6f, 49f), Size(68f, 2f))
        }
    }
}

private const val PICTURE_WIDTH = 80f
private val PageLine = Color(0xFF8A8F9C)
private val PageEdge = Color(0xFFBFA988)
private val RightCover = Color(0xFFB8436A)
private val LeftCover = Color(0xFF3A68A4)

private fun DrawScope.drawPage() {
    val topLeft = Offset(28f, 10f)
    val page = Size(24f, 36f)
    drawRect(Paper, topLeft, page)
    drawRect(PageEdge, topLeft, page, style = Stroke(1f))
    for ((y, width) in listOf(18f to 16f, 24f to 16f, 30f to 11f)) {
        drawLine(PageLine, Offset(32f, y), Offset(32f + width, y), 2f)
    }
}

private fun DrawScope.drawOpenCover(isRight: Boolean) {
    val hinge = if (isRight) 52f else 28f
    val open = if (isRight) 70f else 10f
    val cover =
        Path().apply {
            moveTo(hinge, 10f)
            lineTo(open, 5f)
            lineTo(open, 41f)
            lineTo(hinge, 46f)
            close()
        }
    drawPath(cover, if (isRight) RightCover else LeftCover)
    // La sombra del pliegue.
    drawRect(Color.Black.copy(alpha = 0.27f), Offset(hinge - 1.5f, 10f), Size(3f, 36f))
}
