package app.raccoontail.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.clipToBounds
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.TitleFont
import kotlin.math.abs

// La faja (obi) es la banda de papel que abraza los libros japoneses. Aquí envuelve lo más
// importante: el número del tomo, la opción elegida y el botón principal.

/** Esquinas casi rectas, como las de una hoja. */
val PaperShape = RoundedCornerShape(3.dp)

/** Título de una pieza: opciones, capítulos y botones. */
val LabelStyle =
    TextStyle(
        fontFamily = TitleFont,
        fontWeight = FontWeight.Bold,
        fontSize = 14.sp,
        lineHeight = 20.sp
    )

private val ButtonStyle = LabelStyle.copy(fontSize = 16.sp, lineHeight = 22.sp)

private val SmallButtonStyle = LabelStyle.copy(fontSize = 15.sp)

private val ButtonHeight = 52.dp
private val SmallButtonHeight = 48.dp

/** Rojo de lo que no se puede deshacer. */
internal val Danger = Color(0xFFA3262A)

/** Color de una banda con un filete fino cerca de cada borde. */
fun Modifier.obi(color: Color, line: Color, lineWidth: Dp = 2.dp): Modifier =
    drawBehind { drawObi(color, line, lineWidth) }

/**
 * La faja que se desliza de una opción a otra de su fila. Cada opción pinta solo el trozo que pasa
 * por ella, como si se viera por una ventana.
 *
 * @param offset a cuántas opciones de aquí está la faja: 0 si es esta, 1 si es la siguiente.
 */
fun Modifier.slidingObi(color: Color, line: Color, offset: () -> Float): Modifier =
    clipToBounds().drawBehind {
        val left = offset() * (size.width + OptionGap.toPx())
        if (abs(left) < size.width) translate(left = left) { drawObi(color, line) }
    }

internal fun DrawScope.drawObi(color: Color, line: Color, lineWidth: Dp = 2.dp) {
    drawRect(color)
    val stripe = Size(size.width, lineWidth.toPx())
    val margin = 3.dp.toPx()
    drawRect(line, topLeft = Offset(0f, margin), size = stripe)
    drawRect(line, topLeft = Offset(0f, size.height - margin - stripe.height), size = stripe)
}

/** Faja con los colores de la obra. El texto de dentro toma el color que se lee en ella. */
@Composable
fun Obi(
    modifier: Modifier = Modifier,
    contentAlignment: Alignment = Alignment.Center,
    content: @Composable BoxScope.() -> Unit
) {
    val colors = LocalBookColors.current
    Box(
        modifier = modifier.obi(colors.main, colors.accent),
        contentAlignment = contentAlignment
    ) {
        CompositionLocalProvider(LocalContentColor provides colors.onMain) { content() }
    }
}

/**
 * Botón principal. Con [isDangerous] va en rojo: lo que hace no se puede deshacer.
 *
 * @param isSmall para los que van en una tarjeta o de dos en dos.
 */
@Composable
fun ObiButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isDangerous: Boolean = false,
    isSmall: Boolean = false,
    enabled: Boolean = true
) {
    val colors = LocalBookColors.current
    val band =
        if (isDangerous) {
            Modifier.obi(Danger, Color.White.copy(alpha = 0.55f), lineWidth = 1.dp)
        } else {
            Modifier.obi(colors.main, colors.accent)
        }
    BookButton(
        text = text,
        color = if (isDangerous) Color.White else colors.onMain,
        onClick = onClick,
        modifier = modifier.fadedUnless(enabled).clip(PaperShape).then(band),
        isSmall = isSmall,
        enabled = enabled
    )
}

/**
 * Botón secundario: papel con el borde del color del texto.
 *
 * @param isSmall para los que van en una tarjeta o de dos en dos. Su borde es más fino.
 * @param icon un dibujo delante del texto.
 */
@Composable
fun PaperButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isSmall: Boolean = false,
    enabled: Boolean = true,
    icon: Painter? = null
) {
    val colors = LocalBookColors.current
    val paper =
        if (isSmall) {
            Modifier.background(colors.sheet).border(1.dp, colors.line, PaperShape)
        } else {
            Modifier.background(colors.paper).border(2.dp, colors.onPaper, PaperShape)
        }
    BookButton(
        text = text,
        color = colors.onPaper,
        onClick = onClick,
        modifier = modifier.fadedUnless(enabled).clip(PaperShape).then(paper),
        isSmall = isSmall,
        enabled = enabled,
        icon = icon
    )
}

private fun Modifier.fadedUnless(enabled: Boolean) = if (enabled) this else alpha(0.45f)

/**
 * Acción menor: un texto subrayado, sin caja.
 *
 * @param isInText empieza donde el texto de encima, y es algo más pequeño.
 */
@Composable
fun LinkButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isInText: Boolean = false
) {
    BookButton(
        text = text,
        color = LocalContentColor.current,
        onClick = onClick,
        modifier = modifier.clip(PaperShape),
        decoration = TextDecoration.Underline,
        isSmall = isInText,
        sidePadding = if (isInText) 0.dp else 16.dp
    )
}

@Composable
private fun BookButton(
    text: String,
    color: Color,
    onClick: () -> Unit,
    modifier: Modifier,
    decoration: TextDecoration? = null,
    isSmall: Boolean = false,
    enabled: Boolean = true,
    icon: Painter? = null,
    sidePadding: Dp = if (isSmall) 10.dp else 16.dp
) {
    Row(
        modifier =
            modifier
                .clickable(enabled = enabled, role = Role.Button, onClick = onClick)
                .heightIn(min = if (isSmall) SmallButtonHeight else ButtonHeight)
                .padding(horizontal = sidePadding, vertical = 10.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally),
        verticalAlignment = Alignment.CenterVertically
    ) {
        if (icon != null) Icon(icon, contentDescription = null, tint = color)
        Text(
            text = text,
            color = color,
            style = if (isSmall) SmallButtonStyle else ButtonStyle,
            textAlign = TextAlign.Center,
            textDecoration = decoration
        )
    }
}

@PiecePreviews
@Composable
private fun ObiButtonPreview() = PiecePreview {
    ObiButton("Empezar tomo 3", onClick = {}, modifier = Modifier.fillMaxWidth())
    PaperButton("Volver a la biblioteca", onClick = {}, modifier = Modifier.fillMaxWidth())
    ObiButton("Quitar", onClick = {}, isDangerous = true)
    LinkButton("Marcar como terminado", onClick = {})
}
