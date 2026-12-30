package app.raccoontail.search

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.shelf.ScreenMargin

/** Las tapas de los libros tumbados. Son oscuras: el texto va en blanco. */
private val Covers =
    listOf(
        Color(0xFF3A68A4),
        Color(0xFFB8436A),
        Color(0xFF23756D),
        Color(0xFF8A6415),
        Color(0xFF69499A),
        Color(0xFFA8512F),
        Color(0xFF2C6474),
        Color(0xFFA53A36)
    )
private val PageLine = Color(0xFFE3D3BE)
private val BookShape = RoundedCornerShape(3.dp, 2.dp, 2.dp, 3.dp)
private val PagesShape = RoundedCornerShape(topStart = 3.dp, bottomStart = 3.dp)

/** El color de cada búsqueda. Lo conserva aunque se borren las de encima. */
internal class RecentColors {
    private val colors = mutableMapOf<String, Color>()

    operator fun get(search: String): Color =
        colors.getOrPut(search) { Covers[colors.size % Covers.size] }
}

/**
 * Una búsqueda reciente: un libro tumbado en la pila. Tocarlo la repite, y la equis de sus hojas
 * lo saca de la pila.
 */
@Composable
internal fun RecentSearch(
    text: String,
    color: Color,
    onClick: () -> Unit,
    onForget: () -> Unit,
    modifier: Modifier
) {
    // Ninguno queda alineado con el de abajo, y siempre asoma por el mismo lado.
    val seed = remember(text) { text.fold(7) { sum, letter -> sum * 31 + letter.code } }
    val left = (seed.mod(3) * 7).dp
    val right = ((seed shr 3).mod(4) * 7).dp
    Row(
        modifier =
            modifier
                .padding(horizontal = ScreenMargin)
                .padding(start = left, end = right, bottom = 1.dp)
                .fillMaxWidth()
                .height(IntrinsicSize.Min)
                .clip(BookShape)
                .background(color)
                .coverEdges(),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier =
                Modifier
                    .weight(1f)
                    .clickable(role = Role.Button, onClick = onClick)
                    .drawBehind { drawSpineLines() }
                    .heightIn(min = 48.dp)
                    .padding(start = 34.dp, top = 8.dp, end = 6.dp, bottom = 8.dp),
            contentAlignment = Alignment.CenterStart
        ) {
            Text(
                text = text,
                color = Color.White,
                style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 21.sp),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        Box(
            modifier =
                Modifier
                    .width(48.dp)
                    .fillMaxHeight()
                    .clickable(role = Role.Button, onClick = onForget)
                    .padding(vertical = 4.dp)
                    .clip(PagesShape)
                    .drawBehind { drawPages() },
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.ic_close),
                contentDescription = stringResource(R.string.search_forget, text),
                modifier = Modifier.size(20.dp),
                tint = TintaInk
            )
        }
    }
}

/** Luz en el borde de arriba de la tapa y sombra en el de abajo. */
private fun Modifier.coverEdges() = drawWithContent {
    drawContent()
    val edge = Size(size.width, 2.dp.toPx())
    drawRect(Color.White.copy(alpha = 0.19f), size = edge)
    drawRect(Color.Black.copy(alpha = 0.2f), Offset(0f, size.height - edge.height), edge)
}

private fun DrawScope.drawSpineLines() {
    for (x in listOf(14.dp, 20.dp)) {
        drawRect(
            color = Color.White.copy(alpha = 0.55f),
            topLeft = Offset(x.toPx(), 0f),
            size = Size(2.dp.toPx(), size.height)
        )
    }
}

/** El canto de las hojas: un renglón cada cuatro. */
private fun DrawScope.drawPages() {
    drawRect(Paper)
    val line = 1.dp.toPx()
    var y = line * 3
    while (y < size.height) {
        drawRect(PageLine, Offset(0f, y), Size(size.width, line))
        y += line * 4
    }
}
