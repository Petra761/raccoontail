package app.raccoontail.identify

import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.R
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.series.coverColors
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ShelfBoard
import app.raccoontail.design.SlidingObi
import app.raccoontail.design.theme.WorkTitleStyle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.flight.coverPlace
import app.raccoontail.shelf.ScreenMargin
import app.raccoontail.shelf.coverTint
import app.raccoontail.ui.components.COVER_RATIO
import app.raccoontail.ui.components.CatalogCover
import app.raccoontail.ui.kindName
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private val WorkCoverWidth = 92.dp
private val WindowShape: Shape = RoundedCornerShape(topStart = 4.dp, topEnd = 4.dp)

/** Una obra del catálogo en su escaparate, con el color de su portada. Tocarlo la elige. */
@Composable
internal fun WorkShowcase(saved: SavedWork, onClick: () -> Unit, modifier: Modifier = Modifier) {
    val (tint, readColors) = rememberCoverTint(saved)
    val work = saved.work
    val colors = LocalBookColors.current
    ShowWindow(
        color = tint,
        modifier =
            modifier.clickable(
                onClickLabel = stringResource(R.string.identify_choose),
                role = Role.Button,
                onClick = onClick
            )
    ) {
        CatalogCover(
            saved = saved,
            modifier = Modifier.coverPlace(workPlace(saved.id)).width(WorkCoverWidth),
            onImage = readColors
        )
        Column(
            Modifier
                .weight(1f)
                .align(Alignment.CenterVertically)
                .padding(vertical = 10.dp)
        ) {
            // Con dos nombres: así se reconoce por el que se sepa.
            Text(
                text = work.mainTitle,
                color = colors.onBackground,
                style = WorkTitleStyle.copy(fontSize = 17.sp, lineHeight = 23.sp)
            )
            work.secondTitle?.let {
                Text(
                    text = it,
                    color = colors.onBackground,
                    style = MaterialTheme.typography.bodyLarge.copy(fontSize = 15.sp)
                )
            }
            Text(
                text = summary(work),
                modifier = Modifier.padding(top = 4.dp),
                color = colors.onBackground.copy(alpha = 0.85f),
                style = MaterialTheme.typography.bodyMedium
            )
        }
        Icon(
            painter = painterResource(R.drawable.ic_chevron_right),
            contentDescription = null,
            modifier = Modifier.align(Alignment.CenterVertically),
            tint = colors.onBackground
        )
    }
}

@Composable
private fun summary(work: CatalogWork): String = listOfNotNull(
    kindName(work.kind),
    // Muchos libros se llaman igual: el autor dice cuál es.
    work.authors.firstOrNull().takeIf { work.kind == SeriesKind.OTHER },
    work.year?.toString(),
    catalogName(work.source)
).joinToString(" · ")

/**
 * El color del escaparate, que sale de la portada cuando ya se ve. Se conserva al deslizar la
 * lista, para calcularlo una sola vez.
 */
@Composable
private fun rememberCoverTint(saved: SavedWork): Pair<Color, ((Bitmap) -> Unit)?> {
    var spine by rememberSaveable(saved.id) { mutableStateOf<Int?>(null) }
    var image by remember(saved.id) { mutableStateOf<Bitmap?>(null) }
    LaunchedEffect(image) {
        val cover = image ?: return@LaunchedEffect
        spine = withContext(Dispatchers.Default) { coverColors(cover).spine }
        image = null
    }
    return coverTint(spine) to if (spine == null) ({ cover: Bitmap -> image = cover }) else null
}

/** El sitio de una obra que todavía se está buscando. */
@Composable
internal fun LoadingShowcase(modifier: Modifier = Modifier) {
    val line = LocalBookColors.current.onBackground.copy(alpha = 0.16f)
    ShowWindow(LocalBookColors.current.paperStrong.copy(alpha = 0.7f), modifier) {
        SlidingObi(
            modifier = Modifier.width(WorkCoverWidth).aspectRatio(COVER_RATIO).background(line),
            isOverPicture = true
        )
        Column(
            modifier = Modifier.weight(1f).align(Alignment.CenterVertically),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            for (width in listOf(0.8f, 0.55f)) {
                Spacer(Modifier.fillMaxWidth(width).height(12.dp).background(line))
            }
        }
    }
}

@Composable
private fun ShowWindow(
    color: Color,
    modifier: Modifier = Modifier,
    content: @Composable RowScope.() -> Unit
) {
    Column(
        Modifier
            .padding(start = ScreenMargin, end = ScreenMargin, bottom = 14.dp)
            .clip(WindowShape)
            .then(modifier)
    ) {
        Row(
            modifier =
                Modifier
                    .fillMaxWidth()
                    .background(color)
                    .heightIn(min = 150.dp)
                    .padding(start = 14.dp, top = 14.dp, end = 8.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.Bottom,
            content = content
        )
        ShelfBoard()
    }
}
