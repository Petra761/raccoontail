package app.raccoontail.ui.components

import android.content.res.Configuration
import androidx.annotation.DrawableRes
import androidx.annotation.StringRes
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.error
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.obi
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.isValidVolume
import app.raccoontail.ui.moveVolume
import kotlinx.coroutines.launch

private const val STEP_MILLIS = 150

private val NumberStyle =
    TextStyle(
        color = TintaInk,
        fontFamily = DisplayFont,
        fontSize = 24.sp,
        lineHeight = 30.sp,
        textAlign = TextAlign.Center
    )

/**
 * El tomo de un libro, en una faja de papel. Se corrige con dos toques o escribiéndolo, por los
 * tomos intermedios como el 4.5. Lo que se puede escribir lo explica [VolumeHelp].
 *
 * @param book de qué libro es, si hay varios. Solo para TalkBack.
 */
@Composable
fun VolumeField(
    volume: String,
    onChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    book: String? = null
) {
    val locale = currentLocale()
    val animates = systemAnimationsEnabled()
    val scope = rememberCoroutineScope()
    // El número nuevo llega desde el lado del botón: 1 si sube, -1 si baja.
    val step = remember { Animatable(0f) }

    fun move(by: Int) {
        val moved = moveVolume(volume, by, locale)
        if (moved == volume) return
        onChange(moved)
        if (!animates) return
        scope.launch {
            step.snapTo(by.toFloat())
            step.animateTo(0f, tween(STEP_MILLIS))
        }
    }

    fun named(text: String) = if (book == null) text else "$text, $book"

    val label = named(stringResource(R.string.edit_volume))
    val wrong = stringResource(R.string.edit_volume_wrong)
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .obi(Paper, LocalBookColors.current.main)
                .heightIn(min = 58.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        StepButton(R.drawable.ic_remove, named(stringResource(R.string.edit_volume_previous))) {
            move(-1)
        }
        BasicTextField(
            value = volume,
            onValueChange = onChange,
            modifier =
                Modifier.weight(1f).semantics {
                    contentDescription = label
                    if (!isValidVolume(volume)) error(wrong)
                },
            textStyle = NumberStyle,
            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
            singleLine = true,
            cursorBrush = SolidColor(TintaInk),
            decorationBox = { text ->
                Box(
                    modifier =
                        Modifier.heightIn(min = 48.dp).graphicsLayer {
                            translationY = 12.dp.toPx() * step.value
                            alpha = 1 - step.value * step.value
                        },
                    contentAlignment = Alignment.Center
                ) {
                    if (volume.isEmpty()) {
                        Text(
                            text = "–",
                            modifier = Modifier.clearAndSetSemantics {},
                            style = NumberStyle.copy(color = TintaInk.copy(alpha = 0.55f))
                        )
                    }
                    text()
                }
            }
        )
        StepButton(R.drawable.ic_add, named(stringResource(R.string.edit_volume_next))) {
            move(1)
        }
    }
}

@Composable
private fun StepButton(@DrawableRes icon: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier =
            Modifier
                .size(width = 50.dp, height = 58.dp)
                .clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            modifier = Modifier.size(24.dp),
            tint = TintaInk
        )
    }
}

/** Qué se puede escribir en [VolumeField]. Si algo de [volumes] no vale, lo dice en rojo. */
@Composable
fun VolumeHelp(volumes: Collection<String>, modifier: Modifier = Modifier) {
    val isValid = volumes.all(::isValidVolume)

    @StringRes val text = if (isValid) R.string.edit_volume_help else R.string.edit_volume_wrong
    Text(
        text = stringResource(text),
        // Al equivocarse, TalkBack lo lee sin mover el foco.
        modifier = modifier.semantics { liveRegion = LiveRegionMode.Polite },
        color =
            if (isValid) {
                LocalBookColors.current.onBackgroundSoft
            } else {
                MaterialTheme.colorScheme.error
            },
        style = MaterialTheme.typography.bodyMedium
    )
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun VolumeFieldPreview() {
    RaccoonTailTheme {
        Surface(color = LocalBookColors.current.background) {
            Column(
                modifier = Modifier.width(320.dp).padding(16.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                VolumeField("4", onChange = {})
                VolumeField("", onChange = {})
                VolumeHelp(listOf("4", ""))
                VolumeHelp(listOf("cuatro"))
            }
        }
    }
}
