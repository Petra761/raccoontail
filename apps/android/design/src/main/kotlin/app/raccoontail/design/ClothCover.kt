package app.raccoontail.design

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.raccoontail.design.theme.DisplayFont

/** Ancho entre alto de una portada. */
const val COVER_RATIO = 2f / 3f

private val Cloth = Color(0xFF5D6478)

/** Una tapa de tela lisa, para un libro sin portada. */
@Composable
fun ClothCover(
    title: String?,
    modifier: Modifier = Modifier,
    showsDoubt: Boolean = false,
    color: Color = Cloth
) {
    Box(
        modifier =
            modifier
                .aspectRatio(COVER_RATIO)
                .clip(RoundedCornerShape(2.dp, 4.dp, 4.dp, 2.dp))
                .background(color)
                .weave()
                .bookEdge()
                .clearAndSetSemantics {}
                .padding(start = 10.dp, top = 8.dp, end = 6.dp),
        contentAlignment = Alignment.TopCenter
    ) {
        val density = LocalDensity.current
        if (showsDoubt) {
            Text(
                text = "?",
                modifier = Modifier.padding(top = 18.dp),
                color = Color.White,
                fontFamily = DisplayFont,
                // Fijo: la portada no crece con la letra.
                fontSize = with(density) { 34.dp.toSp() },
                lineHeight = with(density) { 40.dp.toSp() }
            )
        } else if (title != null) {
            Text(
                text = title,
                color = Color.White,
                style = LabelStyle.copy(
                    fontSize = with(density) { 13.dp.toSp() },
                    lineHeight = with(density) { 17.dp.toSp() }
                ),
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis,
                maxLines = 5
            )
        }
    }
}

/** La trama de la tela: rayas claras en diagonal. */
private fun Modifier.weave() = drawWithCache {
    val gap = 7.dp.toPx()
    val width = 2.dp.toPx()
    val color = Color.White.copy(alpha = 0.06f)
    onDrawBehind {
        var start = 0f
        while (start < size.width + size.height) {
            drawLine(color, Offset(start, 0f), Offset(start - size.height, size.height), width)
            start += gap
        }
    }
}

/** La sombra y el brillo del lomo, a la izquierda de una portada de pie. */
fun Modifier.bookEdge() = drawWithContent {
    drawContent()
    val shade = 2.dp.toPx()
    drawRect(Color.Black.copy(alpha = 0.3f), size = Size(shade, size.height))
    drawRect(
        color = Color.White.copy(alpha = 0.22f),
        topLeft = Offset(shade, 0f),
        size = Size(3.dp.toPx(), size.height)
    )
}
