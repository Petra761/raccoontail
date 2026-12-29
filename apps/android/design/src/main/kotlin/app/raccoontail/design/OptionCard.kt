package app.raccoontail.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Espacio entre las opciones de una fila. */
val OptionGap = 10.dp

/**
 * Una opción de un grupo: una muestra y su nombre. La elegida lleva la faja, para que se
 * distinga sin depender del color.
 *
 * @param bandOffset a cuántas opciones de aquí está la faja, para que se deslice al elegir otra.
 *   Ver [slidingObi].
 * @param sample la muestra. Ocupa el ancho de la ficha.
 */
@Composable
fun OptionCard(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    bandOffset: () -> Float = { if (selected) 0f else 1f },
    sample: @Composable () -> Unit
) {
    val colors = LocalBookColors.current
    val textColor by animateColorAsState(if (selected) colors.onMain else colors.onPaperSoft)
    Column(
        modifier =
            modifier
                .clip(PaperShape)
                .background(colors.sheet)
                .border(1.dp, colors.line, PaperShape)
                .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    ) {
        Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) { sample() }
        Text(
            text = label,
            color = textColor,
            style = LabelStyle.copy(fontSize = 13.sp),
            textAlign = TextAlign.Center,
            maxLines = 1,
            modifier =
                Modifier
                    .fillMaxWidth()
                    .slidingObi(colors.main, colors.accent, bandOffset)
                    .heightIn(min = 28.dp)
                    .padding(vertical = 4.dp)
        )
    }
}

@PiecePreviews
@Composable
private fun OptionCardPreview() = PiecePreview {
    Row(horizontalArrangement = Arrangement.spacedBy(OptionGap)) {
        for (label in listOf("Original", "Serif", "Sans")) {
            OptionCard(label, selected = label == "Serif", {}, Modifier.weight(1f)) {
                Text("Aa", fontSize = 28.sp, modifier = Modifier.padding(vertical = 8.dp))
            }
        }
    }
}
