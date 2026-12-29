package app.raccoontail.reader

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.IntrinsicSize
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsIgnoringVisibility
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.LocalBookColors
import app.raccoontail.design.Obi
import app.raccoontail.design.PaperMenu
import app.raccoontail.design.PaperMenuItem
import app.raccoontail.design.Ribbon
import app.raccoontail.design.RibbonMark
import app.raccoontail.design.RibbonWidth
import app.raccoontail.design.theme.DisplayFont
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.formatVolume
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.delay

private val TopBarHeight = 76.dp

/** Lo que tarda en caer la cinta, en milisegundos. */
private const val RIBBON_FALL = 220

/** Lo que puede tardar en verse la página a la que se salta. */
private val PAGE_ARRIVES = 1.seconds

/** Avance y otros números cortos. */
internal val NumberStyle =
    TextStyle(fontFamily = DisplayFont, fontSize = 17.sp, lineHeight = 24.sp)

private val VolumeNumberStyle =
    TextStyle(fontFamily = DisplayFont, fontSize = 26.sp, lineHeight = 32.sp)

private val ChapterStyle = TextStyle(fontSize = 14.sp, lineHeight = 20.sp)

/** Lo que queda entre el botón de la cinta y el borde derecho: el de los tres puntos. */
private val RibbonEnd = 52.dp

/** Barra de arriba: volver, qué se está leyendo y la cinta. */
@Composable
internal fun ReaderTopBar(
    title: String,
    chapter: String?,
    inLibrary: BookInLibrary?,
    isPageMarked: Boolean,
    onBack: () -> Unit,
    onRibbonClick: () -> Unit,
    onChooseFile: () -> Unit,
    onIdentify: () -> Unit
) {
    val colors = LocalBookColors.current
    Surface(color = colors.paper, contentColor = colors.onPaper, shadowElevation = 4.dp) {
        Column {
            BookHeader(
                inLibrary = inLibrary,
                icon = R.drawable.reader_ic_back,
                iconDescription = stringResource(R.string.reader_back),
                onIconClick = onBack,
                actions = {
                    Ribbon(marked = isPageMarked, onToggle = onRibbonClick)
                    // Sin él queda el hueco: así la cinta no cambia de sitio.
                    Box(Modifier.width(RibbonEnd)) {
                        inLibrary?.let { BookMenu(it.volume, onChooseFile, onIdentify) }
                    }
                }
            ) {
                Text(
                    text = inLibrary?.series?.title ?: title,
                    style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 24.sp),
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
                if (chapter != null) {
                    Text(
                        text = chapter,
                        color = colors.onPaperSoft,
                        style = ChapterStyle,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }
            CoverEdge()
        }
    }
}

/** Los tres puntos: lo que se hace con el libro y no con la lectura. */
@Composable
private fun BookMenu(volume: ShelfVolume, onChooseFile: () -> Unit, onIdentify: () -> Unit) {
    var isOpen by remember { mutableStateOf(false) }
    IconButton(onClick = { isOpen = true }, modifier = Modifier.padding(top = 14.dp)) {
        Icon(
            painter = painterResource(R.drawable.reader_ic_more),
            contentDescription = stringResource(R.string.reader_more)
        )
    }
    if (!isOpen) return
    PaperMenu(onDismiss = { isOpen = false }) {
        if (volume.availableFiles.size > 1) {
            PaperMenuItem(stringResource(R.string.reader_change_file)) {
                isOpen = false
                onChooseFile()
            }
        }
        PaperMenuItem(stringResource(R.string.reader_identify)) {
            isOpen = false
            onIdentify()
        }
    }
}

/** Cabecera de un libro: un botón, el número del tomo en su faja y [content] al lado. */
@Composable
internal fun BookHeader(
    inLibrary: BookInLibrary?,
    @DrawableRes icon: Int,
    iconDescription: String,
    onIconClick: () -> Unit,
    modifier: Modifier = Modifier,
    actions: @Composable () -> Unit = {},
    content: @Composable () -> Unit
) {
    val top = statusBarHeight()
    Row(
        modifier = modifier.heightIn(min = top + TopBarHeight).height(IntrinsicSize.Min),
        verticalAlignment = Alignment.CenterVertically
    ) {
        IconButton(onClick = onIconClick, modifier = Modifier.padding(top = top)) {
            Icon(painter = painterResource(icon), contentDescription = iconDescription)
        }
        inLibrary?.volume?.number?.let { number -> VolumeBand(number, topPadding = top) }
        Column(
            modifier =
                Modifier
                    .weight(1f)
                    .padding(start = 12.dp, top = top + 8.dp, end = 12.dp, bottom = 8.dp)
        ) { content() }
        Row(modifier = Modifier.align(Alignment.Top).padding(top = top)) { actions() }
    }
}

/** Sitio de la hora. Es el mismo aunque se esté ocultando, para que la barra no salte. */
@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun statusBarHeight(): Dp =
    WindowInsets.statusBarsIgnoringVisibility.asPaddingValues().calculateTopPadding()

/**
 * La cinta de una página marcada. Cuelga por fuera de la barra y sin ella se queda corta. Es solo
 * un dibujo: ahí los toques siguen siendo de la página.
 */
@Composable
internal fun PageRibbon(
    isMarked: Boolean,
    controlsVisible: Boolean,
    modifier: Modifier = Modifier
) {
    val top by animateDpAsState(
        targetValue = if (controlsVisible) statusBarHeight() else 0.dp,
        animationSpec = tween(RIBBON_FALL),
        label = "inicio de la cinta"
    )
    val length by animateDpAsState(
        targetValue = if (!isMarked) {
            0.dp
        } else if (controlsVisible) {
            112.dp
        } else {
            42.dp
        },
        animationSpec = tween(RIBBON_FALL),
        label = "largo de la cinta"
    )
    if (length > 0.dp) {
        RibbonMark(
            height = length,
            // Centrada en su botón, que mide 48.
            modifier = modifier.padding(top = top, end = RibbonEnd + (48.dp - RibbonWidth) / 2)
        )
    }
}

/** Número del tomo en una faja de arriba abajo de la barra. */
@Composable
private fun VolumeBand(number: Double, topPadding: Dp) {
    val text = formatVolume(number, LocalConfiguration.current.locales[0])
    val description = stringResource(R.string.reader_volume, text)
    Obi(
        modifier =
            Modifier
                .fillMaxHeight()
                .widthIn(min = 46.dp)
                .clearAndSetSemantics { contentDescription = description }
    ) {
        Text(
            text = text,
            style = VolumeNumberStyle,
            modifier = Modifier.padding(start = 8.dp, top = topPadding, end = 8.dp)
        )
    }
}

/** Canto de la tapa: un filete y una raya más gruesa, con los dos colores de la obra. */
@Composable
internal fun CoverEdge() {
    val colors = LocalBookColors.current
    Box(Modifier.fillMaxWidth().height(2.dp).background(colors.accent))
    Box(Modifier.fillMaxWidth().padding(top = 2.dp).height(4.dp).background(colors.main))
}

/**
 * Barra de abajo: por dónde se va y qué se puede hacer.
 *
 * @param onListenClick `null` con la voz encendida: se maneja desde su barra.
 */
@Composable
internal fun ReaderBottomBar(
    chapter: String?,
    progress: Float,
    sections: List<BookSection>,
    onSeek: (Float) -> Unit,
    onTocClick: () -> Unit,
    onAppearanceClick: () -> Unit,
    onListenClick: (() -> Unit)?
) {
    val colors = LocalBookColors.current
    // Por dónde pasa el dedo en la barra.
    var dragged by remember { mutableStateOf<Float?>(null) }
    // Al soltar se sigue señalando ese punto hasta que llega la página.
    var target by remember(progress) { mutableStateOf<Float?>(null) }
    LaunchedEffect(target) {
        delay(PAGE_ARRIVES)
        target = null
    }
    val shown = dragged ?: target ?: progress

    dragged?.let { SeekBalloon(it, sections) }
    Surface(color = colors.paper, contentColor = colors.onPaper, shadowElevation = 4.dp) {
        Column(
            modifier =
                Modifier
                    .fillMaxWidth()
                    // Encima de la barra de voz no hace falta: ella ya deja el sitio.
                    .then(
                        if (onListenClick != null) Modifier.navigationBarsPadding() else Modifier
                    )
        ) {
            Row(
                modifier = Modifier.padding(start = 16.dp, top = 12.dp, end = 16.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = (if (shown == progress) chapter else sections.titleAt(shown)).orEmpty(),
                    style = LabelStyle,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Text(text = formatPercent(shown), style = NumberStyle)
            }
            SectionBar(
                progress = shown,
                sections = sections,
                onDrag = { dragged = it },
                onSeek = { point ->
                    dragged = null
                    target = point
                    onSeek(point)
                }
            )
            Row(modifier = Modifier.fillMaxWidth()) {
                BarButton(
                    icon = R.drawable.reader_ic_toc,
                    label = stringResource(R.string.reader_toc),
                    onClick = onTocClick,
                    modifier = Modifier.weight(1f),
                    markIcon = R.drawable.reader_ic_toc_dots
                )
                BarButton(
                    icon = R.drawable.reader_ic_appearance,
                    label = stringResource(R.string.reader_appearance),
                    onClick = onAppearanceClick,
                    modifier = Modifier.weight(1f)
                )
                if (onListenClick != null) {
                    BarButton(
                        icon = R.drawable.reader_ic_listen,
                        label = stringResource(R.string.reader_voice_listen),
                        onClick = onListenClick,
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        }
    }
}

/** Botón con el icono encima de su nombre. [markIcon] es la parte con el color de la obra. */
@Composable
private fun BarButton(
    @DrawableRes icon: Int,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    @DrawableRes markIcon: Int? = null
) {
    Column(
        modifier =
            modifier
                .clickable(role = Role.Button, onClick = onClick)
                .heightIn(min = 64.dp)
                .padding(vertical = 6.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box {
            BarIcon(icon, LocalContentColor.current)
            markIcon?.let { BarIcon(it, LocalBookColors.current.mark) }
        }
        Text(
            text = label,
            style = LabelStyle.copy(fontSize = 13.sp, lineHeight = 18.sp),
            textAlign = TextAlign.Center
        )
    }
}

/** Sin descripción: el nombre ya está escrito debajo. */
@Composable
private fun BarIcon(@DrawableRes icon: Int, tint: Color) =
    Icon(painter = painterResource(icon), contentDescription = null, tint = tint)
