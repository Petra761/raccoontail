package app.raccoontail.flight

import androidx.activity.compose.BackHandler
import androidx.compose.animation.core.EaseInOutCubic
import androidx.compose.animation.core.EaseOutCubic
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.geometry.toRect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.PointerEventPass
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import androidx.compose.ui.util.lerp
import app.raccoontail.R
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.design.AnimatedLogo
import app.raccoontail.design.BookTheme
import app.raccoontail.design.COVER_RATIO
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.domain.OpeningSide
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.openingSide
import app.raccoontail.shelf.StandingCover
import app.raccoontail.shelf.progressText
import app.raccoontail.ui.components.ProgressBand
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import java.io.File
import kotlin.math.max

/** El libro se dibuja con este ancho, el de la ficha, y de camino solo se escala. */
private val BookWidth = 132.dp
private val BandBottom = 20.dp
private val LogoWidth = 158.dp

/** Lo que ocupa a lo ancho en el centro de la pantalla. */
private const val CENTER_WIDTH = 0.64f

/** Con cuánta perspectiva gira la tapa. */
private const val CAMERA_DISTANCE = 24f

/** Dónde se pone de pie el libro del mini reproductor, en partes de la pantalla. */
private const val STANDING_WIDTH = 0.37f
private const val STANDING_CENTER = 0.77f

/** Lo grueso que se ve de canto el libro tumbado, en partes de su alto, al girarse. */
private const val SPINE_THICKNESS = 0.34f

/**
 * El libro que va o viene del lector, encima de toda la app. Ver [BookFlightState].
 *
 * @param lyingBook dibuja el libro tumbado del mini reproductor.
 * @param onCancel se pulsó atrás a medio camino. Si el lector ya está abierto, hay que cerrarlo.
 */
@Composable
fun FlyingBook(
    state: BookFlightState,
    lyingBook: @Composable () -> Unit,
    onCancel: (isReaderOpen: Boolean) -> Unit
) {
    val book = state.flight.book ?: return
    val palette = rememberBookPalette(book.volume.spineColor, book.volume.accentColor)
    var screen by remember { mutableStateOf(IntSize.Zero) }
    BackHandler { onCancel(state.cancel()) }
    BookTheme(palette) {
        val background = MaterialTheme.colorScheme.background
        Box(
            Modifier
                .fillMaxSize()
                .onSizeChanged { screen = it }
                // Lo de debajo no se puede tocar mientras tanto.
                .pointerInput(Unit) {
                    awaitPointerEventScope {
                        while (true) {
                            awaitPointerEvent(PointerEventPass.Initial)
                                .changes
                                .forEach { it.consume() }
                        }
                    }
                }.drawBehind {
                    if (state.isReaderBelow) {
                        // La sombra de la tapa sobre la página.
                        drawRect(Color.Black, alpha = 0.3f * (1 - state.opened.value))
                    } else {
                        val shade = max(0.9f * state.centered.value, 0.55f * state.grown.value)
                        drawRect(background, alpha = shade)
                    }
                }
        ) {
            if (state.showsLogo) {
                val waiting = stringResource(R.string.book_opening)
                Box(
                    modifier =
                        Modifier
                            .fillMaxSize()
                            .graphicsLayer { alpha = state.waitingSheet.value }
                            .background(background)
                            .clearAndSetSemantics {
                                contentDescription = waiting
                                liveRegion = LiveRegionMode.Polite
                            },
                    contentAlignment = Alignment.Center
                ) {
                    AnimatedLogo(Modifier.width(LogoWidth), palette)
                }
            }
            if (screen != IntSize.Zero) {
                ClosedBook(book, state, screen)
                state.lyingBounds?.let { bounds ->
                    val side = openingSide(book.series.kind)
                    TurningBook(bounds, screen.toSize(), side, state, lyingBook)
                }
            }
        }
    }
}

/** El libro cerrado, con su faja. Al abrirse, la tapa gira sobre el lomo hasta ponerse de canto. */
@Composable
private fun ClosedBook(book: BookInLibrary, state: BookFlightState, screen: IntSize) {
    val volume = book.volume
    val side = openingSide(book.series.kind)
    val isNew = volume.status == ReadingStatus.PENDING
    Box(
        Modifier
            .width(BookWidth)
            .clearAndSetSemantics {}
            .bookInFlight(state, screen.toSize(), side)
    ) {
        StandingCover(volume, book.series.title, BookWidth) {
            LargeCover(volume.coverPath, screen)
            ProgressBand(
                text = progressText(volume),
                isNext = false,
                modifier =
                    Modifier
                        .align(Alignment.BottomCenter)
                        .offset(y = -BandBottom)
                        .fillMaxWidth()
                        .graphicsLayer {
                            if (isNew) {
                                val gone = state.unwrapped.value
                                val toSpine = if (side == OpeningSide.RIGHT_SPINE) -1 else 1
                                translationX = size.width * 1.5f * gone * gone * toSpine
                                rotationZ = 7f * gone * gone * toSpine
                                alpha = 1 - part(gone, 0.7f, 1f)
                            }
                            // Solo mientras cabe entera: al crecer, la portada se recorta.
                            alpha *= 1 - part(state.grown.value, 0f, 0.2f)
                        },
                spineColor = volume.spineColor
            )
        }
    }
}

/** El libro tumbado, que gira hasta ponerse de pie y enseña la portada, o al revés. */
@Composable
private fun TurningBook(
    lying: Rect,
    screen: Size,
    side: OpeningSide,
    state: BookFlightState,
    content: @Composable () -> Unit
) {
    val size = with(LocalDensity.current) { lying.size.toDpSize() }
    Box(
        Modifier
            .requiredSize(size)
            .clearAndSetSemantics {}
            .graphicsLayer {
                val turned = EaseInOutCubic.transform(part(state.stood.value, 0f, 0.8f))
                val narrowed = state.unfolded
                val standing = standingRect(screen)
                val isRight = side == OpeningSide.RIGHT_SPINE
                val spine = if (isRight) standing.right else standing.left
                translationX = lerp(lying.center.x, spine, turned) - size.width.toPx() / 2
                translationY =
                    lerp(lying.center.y, standing.center.y, turned) - size.height.toPx() / 2
                rotationZ = 90f * turned * if (isRight) 1 else -1
                scaleX = lerp(1f, standing.height / lying.width, turned)
                scaleY = lerp(1f, SPINE_THICKNESS, turned) * (1 - narrowed)
                alpha = if (narrowed < 1f) 1f else 0f
            }
    ) { content() }
}

/** Con el libro ya casi de pie, cuánto se ha girado para enseñar la portada. */
private val BookFlightState.unfolded: Float
    get() = EaseOutCubic.transform(part(stood.value, 0.65f, 1f))

/** La portada con más detalle, encima de la pequeña: a pantalla completa se vería borrosa. */
@Composable
private fun LargeCover(path: String?, screen: IntSize) {
    if (path == null) return
    val context = LocalContext.current
    val request =
        remember(path, screen) {
            val width = max(screen.width, (screen.height * COVER_RATIO).toInt())
            ImageRequest
                .Builder(context)
                .data(File(path))
                // Aparte, para que el estante no se quede con esta, que pesa mucho más.
                .memoryCacheKey("$path grande")
                .placeholderMemoryCacheKey(path)
                .size(width, (width / COVER_RATIO).toInt())
                .build()
        }
    Box(Modifier.width(BookWidth)) {
        AsyncImage(
            model = request,
            contentDescription = null,
            modifier = Modifier.matchParentSize(),
            contentScale = ContentScale.Crop
        )
    }
}

/** Coloca, escala, recorta y gira el libro según el momento. */
private fun Modifier.bookInFlight(state: BookFlightState, screen: Size, side: OpeningSide) =
    graphicsLayer {
        if (size.width == 0f) return@graphicsLayer
        val rect = state.bookRect(screen)
        val scale = coverScale(rect, size)
        val isRight = side == OpeningSide.RIGHT_SPINE
        // El lomo es el borde de lo que se ve, que a pantalla completa no es toda la portada.
        val halfWidth = rect.width / scale / 2
        val spine = size.width / 2 + if (isRight) halfWidth else -halfWidth
        transformOrigin = TransformOrigin(spine / size.width, 0.5f)
        translationX = (if (isRight) rect.right else rect.left) - spine
        translationY = rect.center.y - size.height / 2
        scaleX = scale * state.unfolded
        scaleY = scale
        cameraDistance = CAMERA_DISTANCE
        rotationY = 90f * state.opened.value * if (isRight) 1 else -1
        // Sin un sitio del que salir, aparece en el centro.
        alpha =
            if (state.lyingBounds != null) {
                if (state.unfolded > 0f) 1f else 0f
            } else if (state.placeBounds == null) {
                part(max(state.grown.value, state.centered.value), 0f, 0.4f)
            } else {
                1f
            }
    }.drawWithContent {
        val rect = state.bookRect(screen)
        if (rect.width == 0f) return@drawWithContent
        val scale = coverScale(rect, size)
        val sides = (size.width - rect.width / scale) / 2
        val ends = (size.height - rect.height / scale) / 2
        // Entero mientras cabe, para no cortar la faja al quitarla.
        if (sides < 1f && ends < 1f) {
            drawContent()
        } else {
            clipRect(sides, ends, size.width - sides, size.height - ends) {
                this@drawWithContent.drawContent()
            }
        }
    }

/** Cuánto hay que ampliar la portada para que llene [rect] sin deformarse. */
private fun coverScale(rect: Rect, cover: Size) =
    max(rect.width / cover.width, rect.height / cover.height)

/** Dónde está el libro: en su sitio, en el centro, llenando la pantalla o a medio camino. */
private fun BookFlightState.bookRect(screen: Size): Rect {
    val from =
        when {
            lyingBounds != null -> standingRect(screen)
            else -> placeBounds ?: centerRect(screen, width = CENTER_WIDTH * 0.8f)
        }
    val near = lerp(from, centerRect(screen, CENTER_WIDTH), centered.value)
    return lerp(near, screen.toRect(), grown.value)
}

private fun standingRect(screen: Size) = centerRect(screen, STANDING_WIDTH)
    .translate(0f, (STANDING_CENTER - 0.5f) * screen.height)

private fun centerRect(screen: Size, width: Float): Rect {
    val halfWidth = screen.width * width / 2
    val halfHeight = halfWidth / COVER_RATIO
    val center = screen.toRect().center
    return Rect(
        center.x - halfWidth,
        center.y - halfHeight,
        center.x + halfWidth,
        center.y + halfHeight
    )
}
