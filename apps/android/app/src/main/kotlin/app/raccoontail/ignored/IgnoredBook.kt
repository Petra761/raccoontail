package app.raccoontail.ignored

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.obi
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.ui.components.ClothCover

/** Con qué se distingue cada motivo: la tela de la tapa y el dibujo de la faja. */
private class ReasonLook(val cloth: Color, @param:DrawableRes val icon: Int)

private val IgnoreReason.look: ReasonLook
    get() =
        when (this) {
            IgnoreReason.DUPLICATE -> ReasonLook(Color(0xFF5B6D6A), R.drawable.ic_duplicate)

            IgnoreReason.REPLACED -> ReasonLook(Color(0xFF5D6478), R.drawable.ic_replaced)

            IgnoreReason.REMOVED_FROM_LIBRARY ->
                ReasonLook(Color(0xFF6D5F78), R.drawable.ic_off_shelf)

            IgnoreReason.UNREADABLE -> ReasonLook(Color(0xFF6F6455), R.drawable.ic_error)
        }

/** Rota por abajo: lo que queda de un libro dañado, en partes de su ancho y de su alto. */
private val TornShape =
    GenericShape { size, _ ->
        val torn =
            listOf(
                1f to 0f,
                1f to 0.34f,
                0.84f to 0.4f,
                0.92f to 0.47f,
                0.7f to 0.52f,
                0.78f to 0.6f,
                0.52f to 0.62f,
                0.6f to 0.72f,
                0.34f to 0.76f,
                0.42f to 0.86f,
                0.2f to 0.88f,
                0f to 1f
            )
        moveTo(0f, 0f)
        torn.forEach { (x, y) -> lineTo(x * size.width, y * size.height) }
        close()
    }

private val TornBand = Color(0xFFA3262A)

/** La tapa de un archivo ignorado, sin nada que diga por qué. Es un dibujo. */
@Composable
internal fun IgnoredCover(reason: IgnoreReason, modifier: Modifier = Modifier) =
    ClothCover(title = null, modifier = modifier, color = reason.look.cloth)

/**
 * Un archivo ignorado, con su motivo dibujado: la copia delante de su original, el reemplazado
 * vencido, el dañado roto. Es un dibujo: el motivo va escrito debajo.
 */
@Composable
internal fun IgnoredBook(reason: IgnoreReason, modifier: Modifier = Modifier) {
    val look = reason.look
    val isTorn = reason == IgnoreReason.UNREADABLE
    val outline = LocalBookColors.current.onBackgroundSoft
    val pose =
        when (reason) {
            IgnoreReason.DUPLICATE -> Modifier.drawBehind {
                val width = 2.dp.toPx()
                drawRoundRect(
                    color = outline,
                    topLeft = Offset(14.dp.toPx(), -8.dp.toPx()),
                    size = size,
                    cornerRadius = CornerRadius(3.dp.toPx()),
                    style =
                        Stroke(
                            width,
                            pathEffect =
                                PathEffect.dashPathEffect(floatArrayOf(width * 2.7f, width * 1.7f))
                        )
                )
            }

            IgnoreReason.REPLACED -> Modifier.graphicsLayer {
                transformOrigin = TransformOrigin(0.5f, 1f)
                rotationZ = 9f
                translationX = 4.dp.toPx()
            }

            else -> Modifier
        }
    Box(modifier.width(98.dp).clearAndSetSemantics {}.then(pose)) {
        val tear = if (isTorn) Modifier.clip(TornShape) else Modifier
        IgnoredCover(reason, Modifier.fillMaxWidth().then(tear))
        val band =
            if (isTorn) {
                Modifier
                    .padding(top = 22.dp)
                    .obi(TornBand, Color.White.copy(alpha = 0.6f))
            } else {
                Modifier
                    .align(Alignment.BottomCenter)
                    .padding(bottom = 26.dp)
                    .obi(Paper, look.cloth)
            }
        Box(band.fillMaxWidth().height(40.dp), contentAlignment = Alignment.Center) {
            Icon(
                painter = painterResource(look.icon),
                contentDescription = null,
                modifier = Modifier.size(26.dp),
                tint = if (isTorn) Color.White else TintaInk
            )
        }
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun IgnoredBookPreview() {
    RaccoonTailTheme {
        Surface {
            Row {
                IgnoreReason.entries.forEach { IgnoredBook(it, Modifier.padding(20.dp)) }
            }
        }
    }
}
