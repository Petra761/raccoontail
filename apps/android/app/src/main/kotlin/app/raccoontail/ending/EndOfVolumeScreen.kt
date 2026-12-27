package app.raccoontail.ending

import android.content.res.Configuration
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.min
import androidx.compose.ui.unit.sp
import androidx.hilt.lifecycle.viewmodel.compose.hiltViewModel
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import app.raccoontail.R
import app.raccoontail.design.BookTheme
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LinkButton
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.RibbonMark
import app.raccoontail.design.obi
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TintaCover
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.formatVolume
import app.raccoontail.shelf.bookEdge
import app.raccoontail.shelf.previewShelf
import app.raccoontail.shelf.shortNumber
import app.raccoontail.ui.components.BookCover
import app.raccoontail.ui.components.COVER_RATIO
import app.raccoontail.ui.components.ShelfBoard
import app.raccoontail.ui.components.Spine
import app.raccoontail.ui.currentLocale

private val SideMargin = 24.dp

/** Más ancho que un celular, los botones y la repisa quedarían desperdigados. */
private val LargestWidth = 480.dp

/** El título no crece más que esto con la letra del sistema: una palabra ya no cabría. */
private val LargestTitle = 44.dp

/** Fin del tomo (V25): lo que se terminó y el que sigue. */
@Composable
fun EndOfVolumeScreen(
    volumeId: Long,
    onBack: () -> Unit,
    onStart: (ShelfVolume) -> Unit,
    onLibrary: () -> Unit
) {
    val viewModel =
        hiltViewModel<EndOfVolumeViewModel, EndOfVolumeViewModel.Factory> { it.create(volumeId) }
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    EndOfVolumeContent(state, onBack, onStart, onLibrary, viewModel::markFinished)
}

/** @param state es `null` mientras se lee de la base de datos. */
@Composable
internal fun EndOfVolumeContent(
    state: EndOfVolumeState?,
    onBack: () -> Unit,
    onStart: (ShelfVolume) -> Unit,
    onLibrary: () -> Unit,
    onMarkFinished: () -> Unit
) {
    // Los colores ya son los del libro que viene.
    val tinting = state?.next ?: state?.volume
    BookTheme(rememberBookPalette(tinting?.spineColor, tinting?.accentColor)) {
        val colors = LocalBookColors.current
        Surface(
            modifier = Modifier.fillMaxSize(),
            color = colors.background,
            contentColor = colors.onBackground
        ) {
            Column(
                modifier =
                    Modifier
                        .verticalScroll(rememberScrollState())
                        .safeDrawingPadding(),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                IconButton(
                    onClick = onBack,
                    modifier = Modifier.align(Alignment.Start).padding(start = 4.dp, top = 14.dp)
                ) {
                    Icon(
                        painter = painterResource(R.drawable.ic_back_book),
                        contentDescription = stringResource(R.string.action_back)
                    )
                }
                if (state == null) return@Column

                Title(state)
                Shelf(state)
                Buttons(state, onStart, onLibrary, onMarkFinished)
            }
        }
    }
}

@Composable
private fun ColumnScope.Title(state: EndOfVolumeState) {
    val number = shortNumber(state.volume)
    val text =
        when {
            number == null && state.isFinished -> R.string.end_finished_book
            number == null -> R.string.end_book
            state.isFinished -> R.string.end_finished_volume
            else -> R.string.end_volume
        }
    val size = with(LocalDensity.current) { min(36.sp.toDp(), LargestTitle).toSp() }
    Text(
        text = stringResource(text, number ?: state.series.title),
        style = TextStyle(fontFamily = DisplayFont, fontSize = size, lineHeight = size * 1.28f),
        // El título de un libro puede ser muy largo.
        maxLines = 5,
        overflow = TextOverflow.Ellipsis,
        modifier =
            Modifier
                .align(Alignment.Start)
                .padding(start = SideMargin, top = 26.dp, end = SideMargin)
                .semantics { heading() }
    )
}

/** La repisa: a la izquierda lo leído, de lomo; a la derecha, el tomo que sigue o su hueco. */
@Composable
private fun Shelf(state: EndOfVolumeState) {
    val volume = state.volume
    Row(
        modifier =
            Modifier
                .padding(start = SideMargin, top = 44.dp, end = SideMargin - 3.dp)
                .widthIn(max = LargestWidth)
                .fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.Bottom
    ) {
        if (volume.number == null) {
            Box {
                Cover(volume, state.series.title, Modifier)
                if (!state.isFinished) {
                    BrowsedRibbon(LocalBookColors.current.mark, Modifier.align(Alignment.TopCenter))
                }
            }
            return@Row
        }
        Row(verticalAlignment = Alignment.Bottom) {
            state.previous?.let {
                BigSpine(it, state.series.title, Modifier.width(50.dp).height(258.dp))
            }
            Box {
                BigSpine(volume, state.series.title, Modifier.width(56.dp).height(266.dp))
                if (!state.isFinished) BrowsedRibbon(Paper, Modifier.align(Alignment.TopCenter))
            }
        }
        val next = state.next
        val missing = state.missingNumber
        // La faja sobresale un poco por cada lado del libro.
        val place = Modifier.weight(1f, fill = false).padding(start = 16.dp).width(190.dp)
        if (next != null) {
            Box(modifier = place, contentAlignment = Alignment.BottomCenter) {
                Cover(next, state.series.title, Modifier.padding(horizontal = 3.dp))
                NextBand(shortNumber(next).orEmpty())
            }
        } else if (missing != null) {
            Gap(formatVolume(missing, currentLocale()), place.padding(horizontal = 3.dp))
        }
    }
    ShelfBoard(isThick = true)
}

@Composable
private fun Cover(volume: ShelfVolume, title: String, modifier: Modifier) {
    BookCover(
        path = volume.coverPath,
        modifier = modifier.widthIn(max = 184.dp).bookEdge(),
        title = title
    )
}

@Composable
private fun BigSpine(volume: ShelfVolume, title: String, modifier: Modifier) {
    Spine(volume.spineColor, shortNumber(volume), modifier, title = title, isLarge = true)
}

/** La cinta de un tomo que solo se ojeó: sigue a medias. */
@Composable
private fun BrowsedRibbon(color: Color, modifier: Modifier) =
    RibbonMark(height = 52.dp, modifier = modifier, width = 18.dp, color = color)

/** La faja del tomo que sigue. Va en el azul de la app: en el del tomo se perdería. */
@Composable
private fun NextBand(number: String) {
    Box(
        modifier =
            Modifier
                .padding(bottom = 42.dp)
                .fillMaxWidth()
                .obi(TintaCover, Color.White.copy(alpha = 0.7f), lineWidth = 1.dp)
                .heightIn(min = 46.dp)
                .padding(horizontal = 8.dp, vertical = 10.dp),
        contentAlignment = Alignment.Center
    ) {
        Text(
            text = stringResource(R.string.end_next, number),
            color = Color.White,
            style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 22.sp),
            textAlign = TextAlign.Center
        )
    }
}

/** El sitio del tomo que falta, dibujado con rayas y abierto por abajo. */
@Composable
private fun Gap(number: String, modifier: Modifier) {
    val colors = LocalBookColors.current
    val line = colors.onBackgroundSoft
    Column(
        modifier =
            modifier
                .aspectRatio(COVER_RATIO)
                .drawBehind {
                    val width = 3.dp.toPx()
                    val side = width / 2
                    val outline =
                        Path().apply {
                            moveTo(side, size.height)
                            lineTo(side, side)
                            lineTo(size.width - side, side)
                            lineTo(size.width - side, size.height)
                        }
                    val dashes =
                        PathEffect.dashPathEffect(floatArrayOf(8.dp.toPx(), 5.dp.toPx()))
                    drawPath(outline, line, style = Stroke(width, pathEffect = dashes))
                }.padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = number,
            color = colors.onBackgroundSoft,
            fontFamily = DisplayFont,
            // Fijo: es un dibujo, y el texto de debajo ya dice el número.
            fontSize = with(LocalDensity.current) { 48.dp.toSp() },
            modifier = Modifier.clearAndSetSemantics {}
        )
        Text(
            text = stringResource(R.string.end_missing, number),
            color = colors.onBackgroundSoft,
            style = LabelStyle.copy(fontSize = 15.sp, lineHeight = 21.sp),
            textAlign = TextAlign.Center
        )
    }
}

@Composable
private fun Buttons(
    state: EndOfVolumeState,
    onStart: (ShelfVolume) -> Unit,
    onLibrary: () -> Unit,
    onMarkFinished: () -> Unit
) {
    Column(
        modifier =
            Modifier
                .padding(start = SideMargin, top = 48.dp, end = SideMargin, bottom = 24.dp)
                .widthIn(max = LargestWidth)
                .fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        val library = stringResource(R.string.end_library)
        val next = state.next
        if (next == null) {
            ObiButton(library, onLibrary, Modifier.fillMaxWidth())
        } else {
            ObiButton(
                text = stringResource(R.string.end_start, shortNumber(next).orEmpty()),
                onClick = { onStart(next) },
                modifier = Modifier.fillMaxWidth()
            )
            PaperButton(library, onLibrary, Modifier.fillMaxWidth())
        }
        if (!state.isFinished) {
            LinkButton(stringResource(R.string.end_mark_finished), onMarkFinished)
        }
    }
}

@Preview(name = "Claro", locale = "es", heightDp = 850)
@Preview(
    name = "Oscuro",
    locale = "es",
    heightDp = 850,
    uiMode = Configuration.UI_MODE_NIGHT_YES
)
@Preview(name = "Letra grande", locale = "es", fontScale = 2f)
@Composable
private fun EndOfVolumePreview() {
    val series = previewShelf().first()
    RaccoonTailTheme {
        EndOfVolumeContent(EndOfVolumeState(series, series.volumes[1]), {}, {}, {}, {})
    }
}
