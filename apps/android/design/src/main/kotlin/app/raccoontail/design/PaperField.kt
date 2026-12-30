package app.raccoontail.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Campo para escribir en un renglón de papel, con su nombre encima.
 *
 * @param error qué hay que corregir. Va debajo, en rojo, y TalkBack lo lee con el campo.
 * @param singleLine en `false`, crece con lo que se escribe.
 * @param leading un dibujo delante del texto, como la lupa de una búsqueda.
 */
@Composable
fun PaperField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    error: String? = null,
    singleLine: Boolean = true,
    keyboardOptions: KeyboardOptions = KeyboardOptions.Default,
    keyboardActions: KeyboardActions = KeyboardActions.Default,
    leading: (@Composable () -> Unit)? = null
) {
    val colors = LocalBookColors.current
    val errorColor = MaterialTheme.colorScheme.error
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        // TalkBack ya lee el nombre en el propio campo.
        Text(
            text = label,
            modifier = Modifier.clearAndSetSemantics {},
            color = colors.onBackgroundSoft,
            style = LabelStyle
        )
        BasicTextField(
            value = value,
            onValueChange = onValueChange,
            modifier =
                Modifier.fillMaxWidth().semantics {
                    contentDescription = label
                    if (error != null) error(error)
                },
            textStyle =
                LabelStyle.copy(color = colors.onPaper, fontSize = 17.sp, lineHeight = 24.sp),
            keyboardOptions = keyboardOptions,
            keyboardActions = keyboardActions,
            singleLine = singleLine,
            cursorBrush = SolidColor(colors.mark),
            decorationBox = { text ->
                Row(
                    modifier =
                        Modifier
                            .paperLine(colors, if (error == null) colors.mark else errorColor)
                            .heightIn(min = 52.dp)
                            .padding(horizontal = 12.dp, vertical = 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    leading?.invoke()
                    Box(Modifier.weight(1f)) { text() }
                }
            }
        )
        if (error != null) {
            Text(
                text = error,
                modifier = Modifier.clearAndSetSemantics {},
                color = errorColor,
                style = LabelStyle
            )
        }
    }
}

/** Una hoja con el renglón de abajo marcado con [line]. */
private fun Modifier.paperLine(colors: BookColors, line: Color) = clip(PaperShape)
    .background(colors.sheet)
    .border(1.dp, colors.line, PaperShape)
    .drawWithContent {
        drawContent()
        val height = 3.dp.toPx()
        drawRect(line, Offset(0f, size.height - height), Size(size.width, height))
    }

@PiecePreviews
@Composable
private fun PaperFieldPreview() = PiecePreview {
    PaperField("Siete paraguas", {}, label = "Título de la serie o del libro")
    PaperField("", {}, label = "Título", error = "Escribe un título")
}
