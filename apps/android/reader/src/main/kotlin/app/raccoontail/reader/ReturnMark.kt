package app.raccoontail.reader

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentHeight
import androidx.compose.foundation.shape.GenericShape
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors

/** Lo que entra el corte del extremo, como el de una cinta. */
private val Notch = 14.dp

/** Separador que asoma por el lado tras un salto: lleva de vuelta a donde se leía. */
@Composable
internal fun ReturnMark(
    text: String,
    onReturn: () -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier
) {
    val colors = LocalBookColors.current
    val notch = with(LocalDensity.current) { Notch.toPx() }
    val shape =
        remember(notch) {
            GenericShape { size, _ ->
                lineTo(size.width, 0f)
                lineTo(size.width - notch, size.height / 2)
                lineTo(size.width, size.height)
                lineTo(0f, size.height)
                close()
            }
        }
    Surface(
        modifier = modifier,
        shape = shape,
        color = colors.paper,
        contentColor = colors.onPaper,
        shadowElevation = 4.dp
    ) {
        Row(
            modifier = Modifier.height(IntrinsicSize.Min).heightIn(min = 52.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Box(Modifier.fillMaxHeight().width(8.dp).background(colors.main))
            Text(
                text = text,
                style = LabelStyle,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
                modifier =
                    Modifier
                        .weight(1f, fill = false)
                        .clickable(role = Role.Button, onClick = onReturn)
                        .heightIn(min = 52.dp)
                        .wrapContentHeight(Alignment.CenterVertically)
                        .padding(horizontal = 14.dp, vertical = 6.dp)
            )
            IconButton(onClick = onDismiss, modifier = Modifier.padding(end = Notch)) {
                Icon(
                    painter = painterResource(R.drawable.reader_ic_close),
                    contentDescription = stringResource(R.string.reader_return_dismiss)
                )
            }
        }
    }
}
