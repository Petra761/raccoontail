package app.raccoontail.design

import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.SnackbarData
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/** Aviso en una banda de lado a lado. Se usa en un `SnackbarHost`, que decide cuánto dura. */
@Composable
fun NoticeBand(data: SnackbarData) = NoticeBand(
    text = data.visuals.message,
    action = data.visuals.actionLabel,
    onAction = data::performAction
)

@Composable
internal fun NoticeBand(text: String, action: String?, onAction: () -> Unit) {
    // Surface: un toque en el aviso no llega a lo que hay detrás. El color lo pone la faja.
    Surface(color = Color.Transparent, contentColor = Color.White) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .obi(
                        color = LocalBookColors.current.notice,
                        line = Color.White.copy(alpha = 0.55f),
                        lineWidth = 1.dp
                    ).heightIn(min = 56.dp)
                    .padding(start = 20.dp, end = 8.dp)
                    .semantics { liveRegion = LiveRegionMode.Polite },
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = text,
                style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 22.sp),
                modifier = Modifier.weight(1f).padding(vertical = 12.dp)
            )
            if (action != null) LinkButton(action, onClick = onAction)
        }
    }
}

@PiecePreviews
@Composable
private fun NoticeBandPreview() = PiecePreview {
    NoticeBand("Marcador borrado", "Deshacer", onAction = {})
}
