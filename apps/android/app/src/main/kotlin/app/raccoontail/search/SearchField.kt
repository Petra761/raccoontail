package app.raccoontail.search

import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.obi
import app.raccoontail.flight.part

/** Dónde está la lupa en la pantalla principal, desde la derecha: antes de "Ajustes". */
private val MagnifierRight = 100.dp
private val SettingsWidth = 52.dp

/**
 * El campo de la búsqueda, en una faja de lado a lado. Al entrar se despliega desde la lupa, que
 * se convierte en la flecha de volver.
 */
@Composable
internal fun SearchField(field: TextFieldState, events: SearchEvents, unfolded: () -> Float) {
    val focus = remember { FocusRequester() }
    // Solo al entrar: al volver de un resultado, el teclado taparía la lista.
    var hasAskedFocus by rememberSaveable { mutableStateOf(false) }
    LaunchedEffect(Unit) {
        if (!hasAskedFocus) focus.requestFocus()
        hasAskedFocus = true
    }
    val colors = LocalBookColors.current
    val hint = stringResource(R.string.search_hint)
    val style = LabelStyle.copy(color = colors.onPaper, fontSize = 18.sp, lineHeight = 24.sp)
    Row(
        modifier =
            Modifier
                .statusBarsPadding()
                .padding(vertical = 4.dp)
                .fillMaxWidth()
                .unfoldsFromMagnifier(unfolded)
                .obi(colors.paper, colors.mark)
                .heightIn(min = 52.dp)
                .padding(horizontal = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        BackButton(events.onBack, unfolded)
        BasicTextField(
            state = field,
            modifier =
                Modifier
                    .weight(1f)
                    .graphicsLayer { alpha = part(unfolded(), 0.5f, 0.8f) }
                    .focusRequester(focus)
                    .semantics { contentDescription = hint },
            textStyle = style,
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            onKeyboardAction = { events.onRemember() },
            lineLimits = TextFieldLineLimits.SingleLine,
            cursorBrush = SolidColor(colors.mark),
            decorator = { text ->
                // Todo el alto de la faja se puede tocar.
                Box(
                    modifier =
                        Modifier.heightIn(min = 52.dp).padding(horizontal = 4.dp, vertical = 10.dp),
                    contentAlignment = Alignment.CenterStart
                ) {
                    if (field.text.isEmpty()) {
                        Text(
                            text = hint,
                            color = colors.onPaperSoft,
                            style = style,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    text()
                }
            }
        )
        if (field.text.isNotEmpty()) {
            IconButton(
                onClick = {
                    field.clearText()
                    focus.requestFocus()
                }
            ) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.search_clear),
                    tint = colors.onPaper
                )
            }
        }
    }
}

/** La lupa gira y se convierte en la flecha de volver mientras llega a la izquierda. */
@Composable
private fun BackButton(onBack: () -> Unit, unfolded: () -> Float) {
    val color = LocalBookColors.current.onPaper
    val screenWidth = LocalWindowInfo.current.containerSize.width
    IconButton(
        onClick = onBack,
        // Va pegada al borde de la faja.
        modifier = Modifier.graphicsLayer { translationX = foldedEdge(screenWidth, unfolded()) }
    ) {
        Icon(
            painter = painterResource(app.raccoontail.design.R.drawable.design_ic_back),
            contentDescription = stringResource(R.string.action_back),
            modifier = Modifier.graphicsLayer { alpha = part(unfolded(), 0.55f, 0.8f) },
            tint = color
        )
        Icon(
            painter = painterResource(R.drawable.ic_search),
            contentDescription = null,
            modifier =
                Modifier.graphicsLayer {
                    alpha = 1 - part(unfolded(), 0.55f, 0.8f)
                    rotationZ = -90 * part(unfolded(), 0.45f, 0.8f)
                },
            tint = color
        )
    }
}

private fun openPart(unfolded: Float) = EaseOutCubic.transform(part(unfolded, 0f, 0.8f))

/** Dónde empieza la faja: en la lupa al principio y en el borde de la pantalla al final. */
private fun Density.foldedEdge(width: Int, unfolded: Float) =
    (width - MagnifierRight.toPx()) * (1 - openPart(unfolded))

private fun Modifier.unfoldsFromMagnifier(unfolded: () -> Float) = drawWithContent {
    val left = foldedEdge(size.width.toInt(), unfolded())
    if (left == 0f) {
        drawContent()
    } else {
        val right = size.width - SettingsWidth.toPx() * (1 - openPart(unfolded()))
        clipRect(left = left, right = right) { this@drawWithContent.drawContent() }
    }
}
