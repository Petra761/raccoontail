package app.raccoontail.ui.components

import android.content.res.Configuration
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TintaInk

/** Hasta dónde crece la faja con la letra del sistema. Más taparía la portada. */
private const val LARGEST_FONT_SCALE = 1.3f

/**
 * La faja de papel que rodea una portada, con el progreso o "Sigue". TalkBack no la lee: lo
 * dice quien la usa.
 *
 * @param isNext es el tomo que sigue: la faja va en azul y no en crema.
 * @param number el tomo ya escrito, si va dentro de la faja.
 */
@Composable
fun ProgressBand(
    text: String,
    isNext: Boolean,
    modifier: Modifier = Modifier,
    number: String? = null
) {
    val colors = MaterialTheme.colorScheme
    val textColor = if (isNext) colors.onPrimary else TintaInk
    val density = LocalDensity.current
    val bandDensity =
        Density(density.density, density.fontScale.coerceAtMost(LARGEST_FONT_SCALE))
    CompositionLocalProvider(LocalDensity provides bandDensity) {
        Column(
            modifier =
                modifier
                    .clearAndSetSemantics {}
                    .fillMaxWidth()
                    .background(if (isNext) colors.primary else Paper)
                    .padding(
                        horizontal = 2.dp,
                        vertical = if (number == null) 10.dp else 2.dp
                    ),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            if (number == null) {
                Text(
                    text = text,
                    color = textColor,
                    autoSize = TextAutoSize.StepBased(minFontSize = 9.sp, maxFontSize = 17.sp),
                    fontFamily = DisplayFont,
                    lineHeight = 22.sp,
                    maxLines = 1
                )
            } else {
                Text(
                    text = number,
                    color = textColor,
                    fontFamily = DisplayFont,
                    fontSize = 14.sp,
                    lineHeight = 16.sp,
                    maxLines = 1
                )
                Text(
                    text = text,
                    color = textColor,
                    fontWeight = FontWeight.Bold,
                    fontSize = 11.sp,
                    lineHeight = 13.sp,
                    maxLines = 1
                )
            }
        }
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun ProgressBandPreview() {
    RaccoonTailTheme {
        Surface {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                ProgressBand("100 %", isNext = false, modifier = Modifier.width(122.dp))
                ProgressBand("Sin empezar", isNext = false, modifier = Modifier.width(122.dp))
                ProgressBand("60 %", false, Modifier.width(62.dp), number = "2")
                ProgressBand("Sigue", true, Modifier.width(62.dp), number = "4,5")
            }
        }
    }
}
