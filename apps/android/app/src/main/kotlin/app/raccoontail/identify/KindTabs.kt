package app.raccoontail.identify

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.layout.Layout
import androidx.compose.ui.layout.Measurable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Constraints
import androidx.compose.ui.unit.dp
import app.raccoontail.R
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.obi
import app.raccoontail.domain.SeriesKind
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.ui.kindName

private val TabShape = RoundedCornerShape(topStart = 8.dp, topEnd = 8.dp)

/** En qué catálogo se busca: una solapa por tipo. La elegida lleva la faja. */
@Composable
internal fun KindTabs(chosen: SeriesKind, onChoose: (SeriesKind) -> Unit) {
    val colors = LocalBookColors.current
    val group = stringResource(R.string.edit_kind)
    TabLines(
        Modifier
            .fillMaxWidth()
            .drawBehind {
                val line = 3.dp.toPx()
                drawRect(
                    colors.mark,
                    Offset(0f, size.height - line),
                    Size(size.width, line)
                )
            }.padding(horizontal = ScreenMargin)
            .padding(bottom = 3.dp)
            .selectableGroup()
            .semantics { contentDescription = group }
    ) {
        for (kind in SeriesKind.entries) {
            val isChosen = kind == chosen
            Box(
                modifier =
                    Modifier
                        .clip(TabShape)
                        .then(
                            if (isChosen) {
                                Modifier.obi(colors.main, colors.accent)
                            } else {
                                Modifier.background(colors.paperStrong)
                            }
                        ).selectable(isChosen, role = Role.RadioButton) { onChoose(kind) }
                        .heightIn(min = 48.dp)
                        .padding(start = 14.dp, top = 8.dp, end = 14.dp, bottom = 6.dp),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = kindName(kind),
                    color = if (isChosen) colors.onMain else colors.onPaper,
                    style = LabelStyle,
                    textAlign = TextAlign.Center
                )
            }
        }
    }
}

/**
 * Solapas que llenan la línea, cada una según lo largo de su texto. Las que no caben, como pasa
 * con la letra grande, bajan a otra.
 */
@Composable
private fun TabLines(modifier: Modifier, tabs: @Composable () -> Unit) {
    Layout(tabs, modifier) { measurables, constraints ->
        val gap = 6.dp.roundToPx()
        val room = constraints.maxWidth

        fun Measurable.needed() = maxIntrinsicWidth(Constraints.Infinity).coerceAtMost(room)

        val lines = mutableListOf<MutableList<Measurable>>()
        var used = 0
        for (tab in measurables) {
            val width = tab.needed()
            if (lines.isEmpty() || used + gap + width > room) {
                lines += mutableListOf(tab)
                used = width
            } else {
                lines.last() += tab
                used += gap + width
            }
        }
        val placed =
            lines.map { line ->
                val spare = room - gap * (line.size - 1) - line.sumOf { it.needed() }
                line.map { tab ->
                    val width = tab.needed() + spare / line.size
                    tab.measure(constraints.copy(minWidth = width, maxWidth = width, minHeight = 0))
                }
            }
        val heights = placed.map { line -> line.maxOf { it.height } }

        layout(room, heights.sum() + gap * (lines.size - 1).coerceAtLeast(0)) {
            var top = 0
            placed.forEachIndexed { index, line ->
                var left = 0
                for (tab in line) {
                    tab.placeRelative(left, top)
                    left += tab.width + gap
                }
                top += heights[index] + gap
            }
        }
    }
}
