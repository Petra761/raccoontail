package app.raccoontail.identify

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.obi
import app.raccoontail.design.theme.LocalBoardColors
import app.raccoontail.shelf.ScreenMargin

/** Un aviso de lado a lado, en una faja de papel con filetes ocres. */
@Composable
internal fun IdentifyNotice(
    text: String,
    modifier: Modifier = Modifier,
    picture: @Composable () -> Unit
) {
    val colors = LocalBookColors.current
    Row(
        modifier =
            modifier
                .fillMaxWidth()
                .obi(colors.paper, MaterialTheme.colorScheme.tertiary)
                .heightIn(min = 60.dp)
                .padding(horizontal = ScreenMargin, vertical = 13.dp)
                .semantics { liveRegion = LiveRegionMode.Polite },
        horizontalArrangement = Arrangement.spacedBy(12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        picture()
        Text(
            text = text,
            modifier = Modifier.weight(1f),
            color = colors.onPaper,
            style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 22.sp)
        )
    }
}

/** No se pudo preguntar a un catálogo. */
@Composable
internal fun NoSignalPicture() = Icon(
    painter = painterResource(R.drawable.ic_no_signal),
    contentDescription = null,
    tint = LocalBookColors.current.onPaper
)

/** Un libro que llega al sitio donde ya están los otros. */
@Composable
internal fun JoiningPicture() {
    val arrow = LocalBookColors.current.onPaper
    val board = LocalBoardColors.current.edge
    Canvas(Modifier.size(width = 44.dp, height = 40.dp)) {
        scale(size.width / PICTURE_WIDTH, pivot = Offset.Zero) {
            val corner = CornerRadius(1.2f)
            for ((left, color) in Books) {
                drawRoundRect(color, Offset(left, 6f), Size(9f, 28f), corner)
            }
            for ((from, to) in Arrow) drawLine(arrow, from, to, 2f, StrokeCap.Round)
            drawRect(board, Offset(1f, 34f), Size(42f, 3f))
        }
    }
}

private const val PICTURE_WIDTH = 44f

private val Books =
    listOf(3f to Color(0xFF3A68A4), 13f to Color(0xFFB8436A), 30f to Color(0xFFC98A2B))
private val Arrow =
    listOf(
        Offset(27.5f, 20f) to Offset(23.5f, 20f),
        Offset(25.5f, 17.5f) to Offset(23.5f, 20f),
        Offset(23.5f, 20f) to Offset(25.5f, 22.5f)
    )
