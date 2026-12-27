package app.raccoontail.design

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.unit.IntRect
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Popup
import androidx.compose.ui.window.PopupPositionProvider
import androidx.compose.ui.window.PopupProperties

/** Debajo del botón y pegado al lado derecho de la pantalla. */
private class BelowButton(private val gap: Int, private val margin: Int) : PopupPositionProvider {
    override fun calculatePosition(
        anchorBounds: IntRect,
        windowSize: IntSize,
        layoutDirection: LayoutDirection,
        popupContentSize: IntSize
    ) = IntOffset(
        x = windowSize.width - margin - popupContentSize.width,
        y = anchorBounds.bottom + gap
    )
}

/**
 * Menú que cuelga del botón que lo contiene: una hoja con el canto del color de
 * la obra. Se cierra al tocar fuera o con atrás.
 */
@Composable
fun PaperMenu(onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit) {
    val position =
        with(LocalDensity.current) { BelowButton(gap = 4.dp.roundToPx(), 10.dp.roundToPx()) }
    Popup(
        popupPositionProvider = position,
        onDismissRequest = onDismiss,
        // Con el foco dentro, TalkBack entra en el menú y atrás lo cierra.
        properties = PopupProperties(focusable = true)
    ) { PaperMenuContent(content) }
}

@Composable
internal fun PaperMenuContent(content: @Composable ColumnScope.() -> Unit) {
    val colors = LocalBookColors.current
    Surface(
        color = colors.paper,
        contentColor = colors.onPaper,
        shape = PaperShape,
        shadowElevation = 6.dp
    ) {
        Column(
            modifier =
                Modifier
                    .width(IntrinsicSize.Max)
                    .widthIn(min = 200.dp, max = 316.dp)
                    .drawWithContent {
                        drawContent()
                        drawRect(colors.main, size = Size(size.width, 4.dp.toPx()))
                    }.padding(top = 4.dp),
            content = content
        )
    }
}

/**
 * Una opción de [PaperMenu], con la línea que la separa de la siguiente.
 *
 * @param isApart una línea doble la separa de las demás: lo que hace no es del día a día.
 */
@Composable
fun PaperMenuItem(text: String, isApart: Boolean = false, onClick: () -> Unit) {
    val line = LocalBookColors.current.paperStrong
    Text(
        text = text,
        style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp),
        modifier =
            Modifier
                .fillMaxWidth()
                .clickable(role = Role.Button, onClick = onClick)
                .drawWithContent {
                    drawContent()
                    val height = 1.dp.toPx()
                    val stripe = Size(size.width, height)
                    if (isApart) {
                        drawRect(line, Offset(0f, 5.dp.toPx()), stripe)
                    } else {
                        drawRect(line, Offset(0f, size.height - height), stripe)
                    }
                }.padding(top = if (isApart) 6.dp else 0.dp)
                .heightIn(min = 52.dp)
                .wrapContentHeight()
                .padding(horizontal = 18.dp, vertical = 8.dp)
    )
}

@PiecePreviews
@Composable
private fun PaperMenuPreview() = PiecePreview {
    PaperMenuContent {
        PaperMenuItem("Cambiar archivo", onClick = {})
        PaperMenuItem("Identificar libro", onClick = {})
    }
}
