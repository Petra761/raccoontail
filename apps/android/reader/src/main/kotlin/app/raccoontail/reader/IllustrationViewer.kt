package app.raccoontail.reader

import android.graphics.Bitmap
import androidx.activity.compose.BackHandler
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.foundation.gestures.calculateCentroid
import androidx.compose.foundation.gestures.calculatePan
import androidx.compose.foundation.gestures.calculateZoom
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.displayCutoutPadding
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.center
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.drawscope.rotate
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.input.pointer.positionChanged
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.LabelStyle
import app.raccoontail.design.PaperShape
import app.raccoontail.design.SlidingObi
import app.raccoontail.design.dashedBorder
import app.raccoontail.design.rememberLateWait
import app.raccoontail.design.systemAnimationsEnabled
import app.raccoontail.design.theme.rgb
import kotlin.math.abs
import kotlinx.coroutines.launch

/** Fondo de los botones: se leen sobre cualquier imagen. */
private val ButtonBackground = Color(0xD1141A26)

/** Papel de la miniatura, como el de una foto instantánea. */
private val PhotoPaper = Color(0xFFF7F2EA)

/** Mientras no se conoce la ilustración, se le da esta forma. */
private const val LOADING_RATIO = 4f / 3f
private val LoadingBackground = Color(0xFF24262D)
private val FrameColor = Color(0xFFC3C8D6)

/** Lado largo de la miniatura. */
private val ThumbnailSide = 104.dp

/**
 * Ilustraciones a pantalla completa (V24). Va encima de la página, que no se mueve: al cerrarlo
 * se sigue donde se estaba.
 *
 * @param first la que se tocó.
 * @param load abre una ilustración, o devuelve `null` si no se puede.
 * @param loadBackground el color que la rodea.
 */
@Composable
internal fun IllustrationViewer(
    illustrations: List<Illustration>,
    first: Int,
    load: suspend (Illustration) -> Bitmap?,
    loadBackground: suspend (Illustration) -> Int,
    onClose: () -> Unit
) {
    BackHandler(onBack = onClose)
    val pager = rememberPagerState(initialPage = first) { illustrations.size }
    // Las que el usuario enderezó. Las demás anchas se ven giradas.
    var upright by rememberSaveable { mutableStateOf(emptyList<Int>()) }

    // Con pointerInput, los toques en los huecos no llegan a la página de debajo.
    BoxWithConstraints(Modifier.fillMaxSize().background(Color.Black).pointerInput(Unit) {}) {
        val isPortrait = maxHeight > maxWidth

        // Con el celular acostado, las anchas ya caben: no hay nada que girar.
        fun canRotate(page: Int) = isPortrait && illustrations[page].isWide

        HorizontalPager(state = pager, modifier = Modifier.fillMaxSize()) { page ->
            IllustrationPage(
                illustration = illustrations[page],
                name =
                    illustrations[page].description
                        ?: stringResource(R.string.reader_illustration),
                isRotated = canRotate(page) && page !in upright,
                load = load,
                loadBackground = loadBackground
            )
        }

        val current = pager.currentPage
        ViewerButtons(
            position = current + 1,
            count = illustrations.size,
            isRotated = if (canRotate(current)) current !in upright else null,
            onRotate = {
                upright = if (current in
                    upright
                ) {
                    upright - current
                } else {
                    upright + current
                }
            },
            onClose = onClose
        )
    }
}

/** @param isRotated `null` si no tiene sentido girarla: no hay botón. */
@Composable
private fun BoxScope.ViewerButtons(
    position: Int,
    count: Int,
    isRotated: Boolean?,
    onRotate: () -> Unit,
    onClose: () -> Unit
) {
    Row(
        modifier =
            Modifier
                .align(Alignment.TopCenter)
                .fillMaxWidth()
                .displayCutoutPadding()
                .padding(12.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Box(Modifier.clip(PaperShape).background(ButtonBackground)) {
            ViewerButton(R.drawable.reader_ic_close, stringResource(R.string.reader_close), onClose)
        }
        Row(
            modifier =
                Modifier
                    .clip(PaperShape)
                    .background(ButtonBackground)
                    .heightIn(min = 48.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            val name = stringResource(R.string.reader_illustration_position, position, count)
            Row(
                modifier =
                    Modifier
                        .padding(horizontal = 14.dp)
                        .clearAndSetSemantics { contentDescription = name },
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$position",
                    color = Color.White,
                    style = NumberStyle.copy(fontSize = 20.sp),
                    modifier = Modifier.alignByBaseline()
                )
                Text(
                    text = stringResource(R.string.reader_illustration_count, count),
                    color = Color.White,
                    style = LabelStyle,
                    modifier = Modifier.alignByBaseline()
                )
            }
            if (isRotated != null) {
                Box(Modifier.width(1.dp).height(48.dp).background(Color.White.copy(alpha = 0.35f)))
                ViewerButton(
                    icon = R.drawable.reader_ic_rotate,
                    description =
                        stringResource(
                            if (isRotated) {
                                R.string.reader_illustration_straighten
                            } else {
                                R.string.reader_illustration_rotate
                            }
                        ),
                    onClick = onRotate
                )
            }
        }
    }
}

@Composable
private fun ViewerButton(icon: Int, description: String, onClick: () -> Unit) {
    Box(
        modifier = Modifier.size(48.dp).clickable(role = Role.Button, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        Icon(
            painter = painterResource(icon),
            contentDescription = description,
            tint = Color.White
        )
    }
}

/** En qué está una ilustración. */
private sealed interface LoadState {
    data object Loading : LoadState

    data object Failed : LoadState

    data class Ready(val image: ImageBitmap) : LoadState
}

/** El marco vacío de una ilustración que no se abre. */
@Composable
private fun FailedIllustration() {
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
        Box(
            modifier =
                Modifier
                    .fillMaxWidth(0.62f)
                    .aspectRatio(LOADING_RATIO)
                    .dashedBorder(FrameColor, width = 2.5.dp),
            contentAlignment = Alignment.Center
        ) {
            Icon(
                painter = painterResource(R.drawable.reader_ic_no_image),
                contentDescription = null,
                modifier = Modifier.size(64.dp),
                tint = FrameColor
            )
        }
        Text(
            text = stringResource(R.string.reader_illustration_failed),
            color = Color.White,
            style = LabelStyle.copy(fontSize = 16.sp, lineHeight = 24.sp),
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(horizontal = 36.dp).padding(top = 22.dp)
        )
    }
}

@Composable
private fun IllustrationPage(
    illustration: Illustration,
    name: String,
    isRotated: Boolean,
    load: suspend (Illustration) -> Bitmap?,
    loadBackground: suspend (Illustration) -> Int
) {
    var state by remember { mutableStateOf<LoadState>(LoadState.Loading) }
    var background by remember { mutableStateOf(Color.Black) }
    LaunchedEffect(illustration) {
        launch { background = rgb(loadBackground(illustration)) }
        state = load(illustration)?.let { LoadState.Ready(it.asImageBitmap()) } ?: LoadState.Failed
    }

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize().background(background),
        contentAlignment = Alignment.Center
    ) {
        val isLate = rememberLateWait(state == LoadState.Loading)
        when (val loaded = state) {
            LoadState.Loading ->
                if (isLate) {
                    SlidingObi(
                        modifier =
                            Modifier
                                .fillMaxWidth()
                                .aspectRatio(LOADING_RATIO)
                                .background(LoadingBackground),
                        isOverPicture = true
                    )
                }

            LoadState.Failed -> FailedIllustration()

            is LoadState.Ready -> {
                val screen =
                    with(LocalDensity.current) { Size(maxWidth.toPx(), maxHeight.toPx()) }
                val image = loaded.image
                val zoom =
                    remember(image, screen, isRotated) {
                        val size = Size(image.width.toFloat(), image.height.toFloat())
                        IllustrationZoom(screen, size, isRotated)
                    }
                Canvas(
                    Modifier
                        .fillMaxSize()
                        .zoomGestures(zoom)
                        .semantics { contentDescription = name }
                ) {
                    translate(center.x + zoom.offset.x, center.y + zoom.offset.y) {
                        drawCentered(image, zoom.fittedSize * zoom.scale, isRotated)
                    }
                }
                if (zoom.scale > 1f) {
                    Thumbnail(
                        image = image,
                        isRotated = isRotated,
                        zoom = zoom,
                        modifier = Modifier.align(Alignment.BottomStart)
                    )
                }
            }
        }
    }
}

/** Dibuja [image] alrededor del punto cero, de modo que se vea del tamaño [seen]. */
private fun DrawScope.drawCentered(image: ImageBitmap, seen: Size, isRotated: Boolean) {
    val size = if (isRotated) Size(seen.height, seen.width) else seen
    val pixels = IntSize(size.width.toInt(), size.height.toInt())
    rotate(degrees = if (isRotated) 90f else 0f, pivot = Offset.Zero) {
        translate(-pixels.width / 2f, -pixels.height / 2f) {
            drawImage(image, dstSize = pixels, filterQuality = FilterQuality.High)
        }
    }
}

/** Foto pequeña con la parte que se ve recuadrada. Al tocarla se va a otra parte. */
@Composable
private fun Thumbnail(
    image: ImageBitmap,
    isRotated: Boolean,
    zoom: IllustrationZoom,
    modifier: Modifier = Modifier
) {
    val seen = zoom.fittedSize
    val side = ThumbnailSide / maxOf(seen.width, seen.height)
    Box(
        modifier =
            modifier
                .padding(start = 16.dp, bottom = 24.dp)
                .rotate(-3f)
                .shadow(6.dp)
                .background(PhotoPaper)
                .padding(start = 5.dp, top = 5.dp, end = 5.dp, bottom = 16.dp)
    ) {
        Canvas(
            Modifier
                .size(width = side * seen.width, height = side * seen.height)
                .pointerInput(zoom) {
                    awaitEachGesture {
                        var change = awaitFirstDown()
                        while (change.pressed) {
                            val position = change.position
                            zoom.centerOn(Offset(position.x / size.width, position.y / size.height))
                            change.consume()
                            change = awaitPointerEvent().changes.firstOrNull() ?: break
                        }
                    }
                }
        ) {
            translate(center.x, center.y) { drawCentered(image, size, isRotated) }
            val part = zoom.visiblePart
            val left = part.left * size.width
            val top = part.top * size.height
            val right = part.right * size.width
            val bottom = part.bottom * size.height
            clipRect(left, top, right, bottom, ClipOp.Difference) {
                drawRect(Color.Black.copy(alpha = 0.6f))
            }
            drawRect(
                color = Color.White,
                topLeft = Offset(left, top),
                size = Size(right - left, bottom - top),
                style = Stroke(2.dp.toPx())
            )
        }
    }
}

/** Doble toque, pellizco y arrastre. Lo que no se usa pasa a la ilustración de al lado. */
private fun Modifier.zoomGestures(zoom: IllustrationZoom): Modifier = composed {
    val scope = rememberCoroutineScope()
    val animates = systemAnimationsEnabled()
    pointerInput(zoom, animates) {
        detectTapGestures(
            onDoubleTap = { point ->
                if (animates) scope.launch { zoom.animateToggle(point) } else zoom.toggle(point)
            }
        )
    }.pointerInput(zoom) {
        awaitEachGesture {
            awaitFirstDown(requireUnconsumed = false)
            var isOurs = false
            var dragged = Offset.Zero
            do {
                val event = awaitPointerEvent()
                val pan = event.calculatePan()
                if (event.changes.count { it.pressed } > 1) {
                    isOurs = true
                    zoom.zoomBy(event.calculateZoom(), event.calculateCentroid(useCurrent = false))
                    zoom.panBy(pan)
                } else if (isOurs) {
                    zoom.panBy(pan)
                } else if (zoom.scale > 1f) {
                    dragged += pan
                    if (dragged.getDistance() > viewConfiguration.touchSlop) {
                        val left = zoom.panBy(dragged)
                        // Ya estaba en el borde: el gesto es para pasar a la de al lado.
                        val isSideways = abs(dragged.x) > abs(dragged.y)
                        if (isSideways && left.x == dragged.x) return@awaitEachGesture
                        isOurs = true
                    }
                }
                if (isOurs) event.changes.forEach { if (it.positionChanged()) it.consume() }
            } while (event.changes.any { it.pressed })
        }
    }
}
