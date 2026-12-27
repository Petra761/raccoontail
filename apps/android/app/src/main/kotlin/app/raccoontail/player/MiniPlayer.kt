package app.raccoontail.player

import android.content.res.Configuration
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.WindowInsetsSides
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.only
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.data.series.BookLabel
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.currentLocale

/**
 * Mini reproductor (V28): pausa o detiene la voz sin volver al libro. Tocar el nombre lo abre.
 *
 * Va pegado al borde de abajo, así que deja libre él mismo la barra de Android.
 */
@Composable
fun MiniPlayer(
    state: MiniPlayerState,
    onOpen: () -> Unit,
    onPlayPause: () -> Unit,
    onStop: () -> Unit
) {
    Surface(color = MaterialTheme.colorScheme.surfaceContainer) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .windowInsetsPadding(
                        WindowInsets.safeDrawing.only(
                            WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom
                        )
                    ).padding(horizontal = 4.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onPlayPause) {
                Icon(
                    painter =
                        painterResource(
                            if (state.playing) R.drawable.ic_pause else R.drawable.ic_play
                        ),
                    contentDescription =
                        stringResource(
                            if (state.playing) R.string.player_pause else R.string.player_resume
                        )
                )
            }
            Column(
                modifier =
                    Modifier
                        .weight(1f)
                        .clickable(
                            onClickLabel = stringResource(R.string.player_open),
                            onClick = onOpen
                        ).heightIn(min = 56.dp)
                        .padding(horizontal = 8.dp, vertical = 8.dp)
            ) {
                val title = state.label?.title
                if (title != null) {
                    Text(
                        text = title,
                        style = MaterialTheme.typography.titleSmall,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
                Text(
                    text = statusText(state),
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }
            IconButton(onClick = onStop) {
                Icon(
                    painter = painterResource(R.drawable.ic_close),
                    contentDescription = stringResource(R.string.player_stop)
                )
            }
        }
    }
}

/** "Tomo 2 · leyendo en voz alta" o, si el libro no tiene tomo, "Leyendo en voz alta". */
@Composable
private fun statusText(state: MiniPlayerState): String {
    if (state.loading) return stringResource(R.string.player_loading)
    val number = state.label?.volumeNumber?.let { formatVolume(it, currentLocale()) }
    return when {
        number == null && state.playing -> stringResource(R.string.player_reading)
        number == null -> stringResource(R.string.player_paused)
        state.playing -> stringResource(R.string.player_volume_reading, number)
        else -> stringResource(R.string.player_volume_paused, number)
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun MiniPlayerPreview() {
    RaccoonTailTheme {
        MiniPlayer(
            state =
                MiniPlayerState(
                    bookUri = "",
                    label = BookLabel("Make Heroine ga Oosugiru!", 2.0),
                    loading = false,
                    playing = true
                ),
            onOpen = {},
            onPlayPause = {},
            onStop = {}
        )
    }
}
