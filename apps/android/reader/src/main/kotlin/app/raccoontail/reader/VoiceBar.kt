package app.raccoontail.reader

import android.icu.text.NumberFormat
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsIgnoringVisibility
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.ElevatedButton
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp

/** Barra de voz (V26): se queda a la vista mientras la voz está encendida. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
internal fun VoiceBar(
    voice: VoiceState,
    chapter: String?,
    onPlayPause: () -> Unit,
    onNextSpeed: () -> Unit,
    onStop: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Deja siempre el mismo sitio a los botones de Android, se vean o no:
                    // si la barra cambiara de alto, el texto se volvería a repartir.
                    .windowInsetsPadding(WindowInsets.navigationBarsIgnoringVisibility)
                    .padding(horizontal = 16.dp, vertical = 4.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                IconButton(onClick = onPlayPause) {
                    Icon(
                        painter =
                            painterResource(
                                if (voice.playing) {
                                    R.drawable.reader_ic_pause
                                } else {
                                    R.drawable.reader_ic_play
                                }
                            ),
                        contentDescription =
                            stringResource(
                                if (voice.playing) {
                                    R.string.reader_voice_pause
                                } else {
                                    R.string.reader_voice_play
                                }
                            )
                    )
                }
                SpeedButton(speed = voice.speed, onClick = onNextSpeed)
                IconButton(onClick = onStop) {
                    Icon(
                        painter = painterResource(R.drawable.reader_ic_close),
                        contentDescription = stringResource(R.string.reader_voice_stop)
                    )
                }
            }
            Row(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp)
            ) {
                Text(
                    text =
                        when {
                            voice.loading -> stringResource(R.string.reader_voice_loading)
                            chapter == null -> stringResource(R.string.reader_voice_reading)
                            else -> stringResource(R.string.reader_voice_chapter, chapter)
                        },
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                voice.sentence?.locations?.totalProgression?.let { progress ->
                    Text(
                        text = formatPercent(progress.toFloat()),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        }
    }
}

/** Muestra la velocidad actual; cada toque pasa a la siguiente. */
@Composable
private fun SpeedButton(speed: Float, onClick: () -> Unit) {
    val locale = LocalConfiguration.current.locales[0]
    val speedText = NumberFormat.getInstance(locale).format(speed.toDouble())
    val description = stringResource(R.string.reader_voice_speed, speedText)
    OutlinedButton(
        onClick = onClick,
        modifier = Modifier.semantics { contentDescription = description }
    ) {
        Text("$speedText×")
    }
}

/** Botones que aparecen al hojear: traer la voz a esta página o volver a la suya. */
@Composable
internal fun BrowsingButtons(
    onListenFromHere: () -> Unit,
    onGoToVoice: () -> Unit,
    modifier: Modifier = Modifier
) {
    Column(modifier = modifier.padding(16.dp), horizontalAlignment = Alignment.End) {
        Button(onClick = onListenFromHere) {
            Text(stringResource(R.string.reader_voice_from_here))
        }
        ElevatedButton(onClick = onGoToVoice) {
            Text(stringResource(R.string.reader_voice_go))
        }
    }
}
