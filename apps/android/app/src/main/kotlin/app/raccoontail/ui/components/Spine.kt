package app.raccoontail.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.layout
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TitleFont
import app.raccoontail.design.theme.rgb
import app.raccoontail.domain.PAPER_SPINE
import app.raccoontail.domain.spineTextColor

private val EdgeWidth = 2.dp

/** Con más cifras, como el tomo 4.5, el número no cabe a tamaño normal. */
private const val SHORT_NUMBER = 2

/** Cuánto crecen las letras de un lomo grande. */
private const val LARGE_SCALE = 1.35f

/**
 * El lomo de un libro. Su tamaño lo pone [modifier]. TalkBack no lo lee: lo anuncia quien lo usa.
 *
 * @param color 0xRRGGBB, o `null` si aún no se ha calculado: se ve en crema.
 * @param number el tomo ya escrito ("4,5"), o `null` si no tiene.
 * @param isLarge para los de 50 dp de ancho o más.
 * @param title si se da, va en vertical. Solo cabe en los lomos altos.
 */
@Composable
fun Spine(
    color: Int?,
    number: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    isLarge: Boolean = false
) {
    val scale = if (isLarge) LARGE_SCALE else 1f
    val background = color ?: PAPER_SPINE
    val textColor = rgb(spineTextColor(background))
    Column(
        modifier =
            modifier
                .clearAndSetSemantics {}
                .clip(RoundedCornerShape(2.dp))
                .background(rgb(background))
                .spineEdges()
                .padding(vertical = 8.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        if (title == null) {
            Spacer(Modifier.weight(1f))
        } else {
            Text(
                text = title,
                modifier = Modifier.weight(1f).fillMaxHeight().readDownwards(),
                color = textColor,
                fontFamily = TitleFont,
                fontWeight = FontWeight.Bold,
                fontSize = fixedSize(12.dp * scale),
                lineHeight = fixedSize(14.dp * scale),
                // En los grandes va abajo, junto al número: arriba cuelga la cinta.
                textAlign = if (isLarge) TextAlign.End else TextAlign.Start,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
        if (isLarge) Spacer(Modifier.height(8.dp))
        if (number != null) {
            Text(
                text = number,
                color = textColor,
                fontFamily = DisplayFont,
                fontSize = fixedSize((if (number.length > SHORT_NUMBER) 8.dp else 11.dp) * scale),
                lineHeight = fixedSize(14.dp * scale),
                softWrap = false,
                maxLines = 1,
                overflow = TextOverflow.Visible
            )
        }
    }
}

/** Un tamaño de letra que no crece con el del sistema: el lomo no crece con él. */
@Composable
private fun fixedSize(size: Dp): TextUnit = with(LocalDensity.current) { size.toSp() }

/** Luz a la izquierda y sombra a la derecha: separan un lomo del siguiente. */
private fun Modifier.spineEdges() = drawWithContent {
    drawContent()
    val edge = Size(EdgeWidth.toPx(), size.height)
    drawRect(Color.White.copy(alpha = 0.22f), size = edge)
    drawRect(
        color = Color.Black.copy(alpha = 0.2f),
        topLeft = Offset(size.width - edge.width, 0f),
        size = edge
    )
}

/** Gira el texto para que se lea de arriba abajo, como en un lomo. */
private fun Modifier.readDownwards() = layout { measurable, constraints ->
    // Se mide tumbado: su largo es el alto disponible.
    val text =
        measurable.measure(
            Constraints(
                minWidth = constraints.maxHeight,
                maxWidth = constraints.maxHeight,
                maxHeight = constraints.maxWidth
            )
        )
    layout(width = text.height, height = constraints.maxHeight) {
        text.placeWithLayer(
            x = (text.height - text.width) / 2,
            y = (text.width - text.height) / 2
        ) {
            rotationZ = 90f
        }
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun SpinePreview() {
    RaccoonTailTheme {
        Surface {
            Column(Modifier.padding(16.dp).width(200.dp)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                    verticalAlignment = Alignment.Bottom
                ) {
                    val tall = Modifier.width(30.dp).height(164.dp)
                    val short = Modifier.width(18.dp).height(90.dp)
                    Spine(0x1D3A65, "1", tall, title = "Serie de ejemplo con un título largo")
                    Spine(null, "2", tall, title = "Ejemplo")
                    Spine(0x7A1E2E, "3", short)
                    Spine(null, "4,5", short)
                    Spine(0x1E5A3A, "12", short)
                    Spine(0x1E5A3A, null, short)
                }
                ShelfBoard()
            }
        }
    }
}
