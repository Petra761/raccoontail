package app.raccoontail.design

import androidx.compose.animation.animateColorAsState
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.res.painterResource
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
 * @param isMultiple se pueden elegir varias a la vez: la elegida lleva además una marca.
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
    isMultiple: Boolean = false,
    bandOffset: () -> Float = { if (selected) 0f else 1f },
    sample: @Composable () -> Unit
) {
    val colors = LocalBookColors.current
    val textColor by animateColorAsState(if (selected) colors.onMain else colors.onPaperSoft)
    Box(
        modifier
            .clip(PaperShape)
            .background(colors.sheet)
            .border(1.dp, colors.line, PaperShape)
            .choosable(selected, isMultiple, onClick)
    ) {
        Column {
            Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                sample()
            }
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
        if (isMultiple && selected) ChosenMark()
    }
}

/** Como [OptionCard], pero en una línea: la muestra, si la hay, va delante del nombre. */
@Composable
fun OptionButton(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    isMultiple: Boolean = false,
    bandOffset: () -> Float = { if (selected) 0f else 1f },
    sample: @Composable () -> Unit = {}
) {
    val colors = LocalBookColors.current
    val textColor by animateColorAsState(if (selected) colors.onMain else colors.onPaper)
    Box(
        modifier =
            modifier
                .clip(PaperShape)
                .background(colors.sheet)
                .slidingObi(colors.main, colors.accent, bandOffset)
                .border(1.dp, colors.line, PaperShape)
                .choosable(selected, isMultiple, onClick)
                .heightIn(min = 56.dp),
        contentAlignment = Alignment.CenterStart
    ) {
        Row(
            modifier = Modifier.padding(start = 8.dp, end = if (isMultiple) 28.dp else 0.dp),
            horizontalArrangement = Arrangement.spacedBy(2.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            sample()
            Text(
                text = label,
                modifier = Modifier.padding(horizontal = 4.dp, vertical = 8.dp),
                color = textColor,
                style = LabelStyle
            )
        }
        if (isMultiple && selected) ChosenMark()
    }
}

/** Se elige una sola de su grupo o, con [isMultiple], se marca y se desmarca. */
private fun Modifier.choosable(selected: Boolean, isMultiple: Boolean, onClick: () -> Unit) =
    if (isMultiple) {
        toggleable(value = selected, role = Role.Checkbox) { onClick() }
    } else {
        selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
    }

@Composable
private fun BoxScope.ChosenMark() {
    val colors = LocalBookColors.current
    Icon(
        painter = painterResource(R.drawable.design_ic_check),
        contentDescription = null,
        modifier =
            Modifier
                .align(Alignment.TopEnd)
                .padding(4.dp)
                .size(20.dp)
                .background(colors.main)
                .padding(3.dp),
        tint = colors.onMain
    )
}

@PiecePreviews
@Composable
private fun OptionCardPreview() = PiecePreview {
    val fonts = listOf("Original", "Serif", "Sans")
    OptionRows("Letra", fonts, chosen = "Serif") { font, itemModifier, bandOffset ->
        OptionCard(font, selected = font == "Serif", {}, itemModifier, false, bandOffset) {
            Text("Aa", Modifier.padding(vertical = 8.dp))
        }
    }
    CardRows(listOf("Leyendo", "Terminado")) { status, itemModifier ->
        OptionButton(status, selected = status == "Leyendo", {}, itemModifier, isMultiple = true)
    }
}
