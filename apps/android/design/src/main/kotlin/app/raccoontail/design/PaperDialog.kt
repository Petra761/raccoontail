package app.raccoontail.design

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog

/**
 * Aviso que pide una respuesta, en una hoja de papel sobre la pantalla.
 *
 * @param buttons uno debajo del otro, con el principal primero. Se ven aunque el texto no quepa.
 */
@Composable
fun PaperDialog(
    title: String,
    onDismiss: () -> Unit,
    buttons: @Composable ColumnScope.() -> Unit,
    picture: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) = Dialog(onDismissRequest = onDismiss) {
    PaperDialogContent(title, buttons, picture, content)
}

@Composable
internal fun PaperDialogContent(
    title: String,
    buttons: @Composable ColumnScope.() -> Unit,
    picture: (@Composable () -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val colors = LocalBookColors.current
    Surface(
        shape = PaperShape,
        color = colors.paper,
        contentColor = colors.onPaper,
        modifier = Modifier.widthIn(max = 342.dp)
    ) {
        Column {
            Column(
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .verticalScroll(rememberScrollState())
            ) {
                picture?.invoke()
                Column(
                    modifier = Modifier.padding(start = 20.dp, top = 20.dp, end = 20.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = title,
                        style = LabelStyle.copy(fontSize = 20.sp, lineHeight = 28.sp),
                        modifier = Modifier.semantics { heading() }
                    )
                    content()
                }
            }
            Column(
                modifier = Modifier.fillMaxWidth().padding(20.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
                content = buttons
            )
        }
    }
}

@PiecePreviews
@Composable
private fun PaperDialogPreview() = PiecePreview {
    PaperDialogContent(
        title = "Falta la voz en inglés",
        buttons = {
            ObiButton("Instalar voz", onClick = {}, modifier = Modifier.fillMaxWidth())
            PaperButton("Cerrar", onClick = {}, modifier = Modifier.fillMaxWidth())
        }
    ) {
        Text("Este libro está en inglés y tu celular no tiene esa voz instalada.")
    }
}
