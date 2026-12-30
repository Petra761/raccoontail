package app.raccoontail.settings

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.wrapContentWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.RoundRect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LightPaper
import app.raccoontail.design.PaperShape
import app.raccoontail.design.theme.RaccoonTailTheme

/** Lo que sube la tapa del mueble por encima de él, y lo que bajan sus patas. */
private val LidHeight = 16.dp
private val FootHeight = 12.dp

/** Lo que la tapa sobresale por cada lado. */
private val LidEdge = 6.dp

private val InsideHeight = 86.dp

/** La madera. Es madera también en oscuro, solo que con menos luz. */
private class Wood(
    /** El cajón, el mueble y su canto. */
    val drawer: Color,
    val body: Color,
    val edge: Color,
    /** Donde le da la luz. */
    val lit: Color,
    val inside: Color,
    val brass: Color
)

private val LightWood =
    Wood(
        drawer = Color(0xFFD9B98B),
        body = Color(0xFFC39D69),
        edge = Color(0xFFA67F4C),
        lit = Color(0xFFE9D1AB),
        inside = Color(0xFF4B3722),
        brass = Color(0xFFB98F3E)
    )
private val DarkWood =
    Wood(
        drawer = Color(0xFF8A6844),
        body = Color(0xFF6D5033),
        edge = Color(0xFF523B25),
        lit = Color(0xFFA07C53),
        inside = Color(0xFF1F150C),
        brass = Color(0xFFA8843F)
    )

@Composable
private fun wood() = if (isSystemInDarkTheme()) DarkWood else LightWood

/** Un mueble de madera con sus cajones, uno debajo de otro. */
@Composable
fun DrawerCabinet(modifier: Modifier = Modifier, drawers: @Composable ColumnScope.() -> Unit) {
    Column(
        modifier =
            modifier
                .padding(start = LidEdge, top = LidHeight, end = LidEdge, bottom = FootHeight)
                .fillMaxWidth()
                .cabinet(wood())
                .padding(start = 8.dp, top = 22.dp, end = 8.dp, bottom = 16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
        content = drawers
    )
}

/**
 * Un cajón abierto. Es un solo botón: se toca entero.
 *
 * @param status qué hay dentro, dicho con palabras.
 * @param contents lo que asoma. Es un dibujo: lo que no cabe se corta.
 */
@Composable
fun Drawer(
    name: String,
    status: String,
    onClick: () -> Unit,
    contents: @Composable RowScope.() -> Unit
) {
    val wood = wood()
    Column(Modifier.fillMaxWidth().clickable(role = Role.Button, onClick = onClick)) {
        Row(
            modifier =
                Modifier
                    .padding(horizontal = 13.dp)
                    .fillMaxWidth()
                    .height(InsideHeight)
                    .clipToBounds()
                    .inside(wood)
                    .padding(horizontal = 12.dp)
                    // Con muchos, los últimos quedan fuera en vez de encogerse.
                    .wrapContentWidth(Alignment.Start, unbounded = true)
                    .clearAndSetSemantics {},
            verticalAlignment = Alignment.Bottom,
            content = contents
        )
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .drawerFront(wood)
                    .padding(start = 16.dp, top = 14.dp, end = 16.dp, bottom = 16.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            LightPaper(isSystemInDarkTheme()) { paper ->
                Column(
                    Modifier
                        .weight(1f)
                        .background(paper, PaperShape)
                        .border(3.dp, wood.brass, PaperShape)
                        .padding(horizontal = 15.dp, vertical = 11.dp)
                ) {
                    Text(name, style = LabelStyle.copy(fontSize = 17.sp, lineHeight = 23.sp))
                    Text(
                        text = status,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
            Spacer(Modifier.size(46.dp, 24.dp).handle(wood))
        }
    }
}

/** El cuerpo del mueble, con su tapa, sus patas y la sombra en el suelo. */
private fun Modifier.cabinet(wood: Wood) = drawWithCache {
    val lidEdge = LidEdge.toPx()
    val lidTop = -LidHeight.toPx()
    val lidBottom = 1.dp.toPx()
    val lidSide = lidTop + (lidBottom - lidTop) * 0.72f
    val slope = 16.dp.toPx()
    val lid =
        Path().apply {
            moveTo(slope - lidEdge, lidTop)
            lineTo(size.width + lidEdge - slope, lidTop)
            lineTo(size.width + lidEdge, lidSide)
            lineTo(size.width + lidEdge, lidBottom)
            lineTo(-lidEdge, lidBottom)
            lineTo(-lidEdge, lidSide)
            close()
        }
    val shade = 14.dp.toPx()
    val sides =
        Brush.horizontalGradient(
            0f to Color.Black.copy(alpha = 0.13f),
            shade / size.width to Color.Transparent,
            1 - shade / size.width to Color.Transparent,
            1f to Color.Black.copy(alpha = 0.13f)
        )
    val foot = Size(26.dp.toPx(), FootHeight.toPx())
    val footMargin = 12.dp.toPx()
    val floor = 8.dp.toPx()
    val shadow =
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.3f),
            1f to Color.Transparent,
            startY = size.height,
            endY = size.height + floor
        )
    val line = Stroke(1.dp.toPx())
    onDrawBehind {
        drawRect(shadow, Offset(0f, size.height), Size(size.width, floor))
        val footTop = size.height
        drawRect(wood.edge, Offset(footMargin, footTop), foot)
        drawRect(wood.edge, Offset(size.width - footMargin - foot.width, footTop), foot)
        drawRect(wood.body)
        drawRect(sides)
        drawRect(wood.edge, style = line)
        drawPath(lid, wood.lit)
    }
}

/** El fondo del cajón, a oscuras por arriba. */
private fun Modifier.inside(wood: Wood) = drawBehind {
    drawRect(wood.inside)
    val shade = 40.dp.toPx()
    drawRect(
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.4f),
            1f to Color.Transparent,
            endY = shade
        ),
        size = Size(size.width, shade)
    )
}

/** El frente del cajón: la veta, el canto con luz y la sombra que da al de abajo. */
private fun Modifier.drawerFront(wood: Wood) = drawWithCache {
    val shadowHeight = 7.dp.toPx()
    val shadow =
        Brush.verticalGradient(
            0f to Color.Black.copy(alpha = 0.3f),
            1f to Color.Transparent,
            startY = size.height,
            endY = size.height + shadowHeight
        )
    val grain = Color.Black.copy(alpha = 0.04f)
    val gap = 13.dp.toPx()
    // La veta baja un poco hacia la derecha.
    val drop = size.width * 0.05f
    val thin = 2.dp.toPx()
    val line = Stroke(1.dp.toPx())
    onDrawBehind {
        val inset = 2.dp.toPx()
        drawRect(
            shadow,
            Offset(inset, size.height),
            Size(size.width - inset * 2, shadowHeight)
        )
        drawRect(wood.drawer)
        clipRect {
            var y = gap - drop
            while (y < size.height) {
                drawLine(grain, Offset(0f, y), Offset(size.width, y + drop), thin)
                y += gap
            }
        }
        drawRect(wood.lit, size = Size(size.width, 5.dp.toPx()))
        val lower = 3.dp.toPx()
        drawRect(wood.body, Offset(0f, size.height - lower), Size(size.width, lower))
        drawRect(wood.edge, style = line)
    }
}

/** El tirador de latón. */
private fun Modifier.handle(wood: Wood) = drawWithCache {
    val round = CornerRadius(size.height)
    val square = CornerRadius(4.dp.toPx())

    fun shape(top: Float) = Path().apply {
        addRoundRect(
            RoundRect(
                rect = size.toRect().translate(0f, top),
                topLeft = square,
                topRight = square,
                bottomRight = round,
                bottomLeft = round
            )
        )
    }
    val handle = shape(0f)
    val shadow = shape(3.dp.toPx())
    val shine =
        Brush.verticalGradient(0f to Color.White.copy(alpha = 0.4f), 0.45f to Color.Transparent)
    onDrawBehind {
        drawPath(shadow, Color.Black.copy(alpha = 0.25f))
        drawPath(handle, wood.brass)
        drawPath(handle, shine)
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun DrawerCabinetPreview() {
    RaccoonTailTheme {
        Surface {
            DrawerCabinet(Modifier.padding(16.dp)) {
                Drawer("Carpetas", "2 carpetas", onClick = {}) {}
                Drawer("Archivos ignorados", "Ninguno", onClick = {}) {}
            }
        }
    }
}
