package app.raccoontail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.PaperShape
import app.raccoontail.design.obi

/**
 * Una portada en su ficha de papel, con el nombre debajo. La elegida lleva la faja. Lo que pasa al
 * tocarla lo pone [modifier].
 */
@Composable
fun CoverCard(
    name: String,
    isSelected: Boolean,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit
) {
    val colors = LocalBookColors.current
    Column(
        Modifier
            .fillMaxHeight()
            .clip(PaperShape)
            .background(colors.sheet)
            .border(1.dp, colors.line, PaperShape)
            .then(modifier)
    ) {
        Box(Modifier.padding(start = 9.dp, top = 9.dp, end = 9.dp)) { picture() }
        Box(
            modifier =
                Modifier
                    .padding(top = 9.dp)
                    .fillMaxWidth()
                    .weight(1f)
                    .then(if (isSelected) Modifier.obi(colors.main, colors.accent) else Modifier)
                    .heightIn(min = 36.dp)
                    .padding(horizontal = 4.dp, vertical = 8.dp),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = name,
                color = if (isSelected) colors.onMain else colors.onPaperSoft,
                style = LabelStyle.copy(fontSize = 13.sp, lineHeight = 18.sp),
                textAlign = TextAlign.Center,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
