package app.raccoontail.ui.components

import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.unit.dp
import app.raccoontail.design.ButtonRow
import app.raccoontail.design.LocalBookColors

/** Lo que tarda en desvanecerse, desde arriba, lo que pasa por debajo de [BottomBar]. */
internal val BottomBarFade = 14.dp

/** Los botones fijos de abajo. Lo que se desliza se desvanece al llegar a ellos. */
@Composable
fun BottomBar(modifier: Modifier = Modifier, buttons: @Composable () -> Unit) {
    val background = LocalBookColors.current.background
    ButtonRow(
        modifier =
            modifier
                .drawBehind {
                    val fade = BottomBarFade.toPx()
                    drawRect(
                        Brush.verticalGradient(
                            listOf(background.copy(alpha = 0f), background),
                            endY = fade
                        )
                    )
                }.navigationBarsPadding()
                .padding(start = 16.dp, top = 10.dp, end = 16.dp, bottom = 16.dp),
        buttons = buttons
    )
}
