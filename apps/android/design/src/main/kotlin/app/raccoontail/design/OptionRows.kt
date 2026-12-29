package app.raccoontail.design

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics

/**
 * Opciones de un grupo, de las que se elige una. La faja se desliza hasta la elegida: cada opción
 * recibe a cuántas de ella está.
 *
 * @param name el grupo, para TalkBack.
 * @param perRowLarge cuántas van en cada fila con la letra grande. Con la normal van todas juntas.
 */
@Composable
fun <T> OptionRows(
    name: String,
    options: List<T>,
    chosen: T,
    modifier: Modifier = Modifier,
    perRowLarge: Int = 2,
    option: @Composable (T, Modifier, bandOffset: () -> Float) -> Unit
) {
    val isOneRow = LocalDensity.current.fontScale <= LARGE_TEXT || options.size <= perRowLarge
    val chosenIndex = options.indexOf(chosen)
    val band =
        animateFloatAsState(
            targetValue = chosenIndex.toFloat(),
            animationSpec = spring(dampingRatio = 0.75f, stiffness = 400f)
        )
    CardRows(
        options = options.indices.toList(),
        modifier = modifier.selectableGroup().semantics { contentDescription = name },
        perRowLarge = perRowLarge
    ) { index, itemModifier ->
        option(options[index], itemModifier) {
            // En varias filas no hay por dónde deslizarse: cambia de sitio sin más.
            (if (isOneRow) band.value else chosenIndex.toFloat()) - index
        }
    }
}

/**
 * Fichas del mismo ancho, en filas de [perRow] o, con la letra grande, de [perRowLarge].
 *
 * @param sameHeight las de una fila miden lo mismo que la más alta. Cada una debe llenar su alto.
 */
@Composable
fun <T> CardRows(
    options: List<T>,
    modifier: Modifier = Modifier,
    perRow: Int = options.size,
    perRowLarge: Int = 2,
    sameHeight: Boolean = false,
    card: @Composable (T, Modifier) -> Unit
) {
    val isLarge = LocalDensity.current.fontScale > LARGE_TEXT
    val columns = if (isLarge) minOf(perRowLarge, perRow) else perRow
    val rowModifier = if (sameHeight) Modifier.height(IntrinsicSize.Max) else Modifier
    Column(modifier, verticalArrangement = Arrangement.spacedBy(OptionGap)) {
        for (row in options.chunked(columns)) {
            Row(rowModifier, horizontalArrangement = Arrangement.spacedBy(OptionGap)) {
                for (option in row) card(option, Modifier.weight(1f))
                repeat(columns - row.size) { Spacer(Modifier.weight(1f)) }
            }
        }
    }
}
