package app.raccoontail.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.drawscope.ContentDrawScope
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.SectionStyle

/**
 * Barra de arriba de una pantalla, del color del fondo.
 *
 * @param isScrolled ya hay algo escondido debajo: enseña el doble filete que la separa.
 * @param onBack sin él no hay botón de volver, como en la principal.
 */
@Composable
fun BookBar(
    isScrolled: Boolean,
    onBack: (() -> Unit)?,
    title: @Composable () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable RowScope.() -> Unit = {}
) {
    val colors = LocalBookColors.current
    val lines by animateFloatAsState(if (isScrolled) 1f else 0f, label = "filete")
    val edges = WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Top)
    CompositionLocalProvider(LocalContentColor provides colors.onBackground) {
        Row(
            modifier =
                modifier
                    .fillMaxWidth()
                    .background(colors.background)
                    .drawWithContent {
                        drawContent()
                        drawDoubleLine(colors, lines)
                    }.windowInsetsPadding(edges)
                    .heightIn(min = 60.dp)
                    .padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            if (onBack == null) {
                Spacer(Modifier.width(12.dp))
            } else {
                IconButton(onClick = onBack) {
                    Icon(
                        painter = painterResource(R.drawable.design_ic_back),
                        contentDescription = stringResource(R.string.design_back)
                    )
                }
            }
            Box(Modifier.weight(1f).padding(horizontal = 4.dp)) { title() }
            actions()
        }
    }
}

/**
 * Título de [BookBar]. El de una obra va con [style] en `WorkTitleStyle`. Con letra grande, se
 * encoge un poco antes que cortarse.
 */
@Composable
fun BarTitle(text: String, style: TextStyle = SectionStyle) {
    val shrinks = LocalDensity.current.fontScale > LARGE_TEXT
    Text(
        text = text,
        modifier = Modifier.semantics { heading() },
        autoSize =
            if (shrinks) {
                TextAutoSize.StepBased(style.fontSize * 0.7f, style.fontSize, stepSize = 0.5.sp)
            } else {
                null
            },
        style = style,
        maxLines = 1,
        overflow = TextOverflow.Ellipsis
    )
}

/** Un filete fino y otro grueso, como los de las fajas. */
private fun ContentDrawScope.drawDoubleLine(colors: BookColors, alpha: Float) {
    val thin = 2.dp.toPx()
    val thick = 3.dp.toPx()
    drawRect(
        color = colors.accent,
        topLeft = Offset(0f, size.height - 7.dp.toPx()),
        size = Size(size.width, thin),
        alpha = alpha
    )
    drawRect(
        color = colors.mark,
        topLeft = Offset(0f, size.height - thick),
        size = Size(size.width, thick),
        alpha = alpha
    )
}

@PiecePreviews
@Composable
private fun BookBarPreview() = PiecePreview {
    BookBar(isScrolled = false, onBack = {}, title = { BarTitle("Revisión") })
    BookBar(isScrolled = true, onBack = {}, title = { BarTitle("Identificar libro") })
}
