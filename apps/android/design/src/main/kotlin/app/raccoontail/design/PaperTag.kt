package app.raccoontail.design

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Un papelito con algo que está puesto, como un filtro. Tocarlo lo quita. */
@Composable
fun PaperTag(text: String, onRemove: () -> Unit, modifier: Modifier = Modifier) {
    val colors = LocalBookColors.current
    val description = stringResource(R.string.design_remove, text)
    // Se toca un poco más de lo que se ve.
    Box(
        modifier =
            modifier
                .clickable(role = Role.Button, onClick = onRemove)
                .semantics { contentDescription = description }
                .heightIn(min = 48.dp),
        contentAlignment = Alignment.Center
    ) {
        Row(
            modifier =
                Modifier
                    .clearAndSetSemantics {}
                    .clip(PaperShape)
                    .background(colors.sheet)
                    .border(1.dp, colors.line, PaperShape)
                    .drawBehind { drawRect(colors.mark, size = Size(5.dp.toPx(), size.height)) }
                    .heightIn(min = 34.dp)
                    .padding(start = 12.dp, end = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(text, color = colors.onPaper, style = LabelStyle.copy(fontSize = 13.sp))
            Icon(
                painter = painterResource(R.drawable.design_ic_close),
                contentDescription = null,
                modifier = Modifier.size(18.dp),
                tint = colors.onPaper
            )
        }
    }
}

@PiecePreviews
@Composable
private fun PaperTagPreview() = PiecePreview {
    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
        PaperTag("Leyendo", onRemove = {})
        PaperTag("Light novel", onRemove = {})
    }
}
