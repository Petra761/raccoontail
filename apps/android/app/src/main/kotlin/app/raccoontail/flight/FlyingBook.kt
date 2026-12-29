package app.raccoontail.flight

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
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
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.toSize
import app.raccoontail.R
import app.raccoontail.data.series.BookInLibrary
import app.raccoontail.design.AnimatedLogo
import app.raccoontail.design.BookTheme
import app.raccoontail.design.rememberBookPalette
import app.raccoontail.domain.OpeningSide
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.openingSide
import app.raccoontail.shelf.StandingCover
import app.raccoontail.shelf.progressText
import app.raccoontail.ui.components.COVER_RATIO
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

/** El libro que va o viene del lector, encima de toda la app. Ver [BookFlightState]. */
@Composable
fun FlyingBook(state: BookFlightState, onCancelReader: () -> Unit) {
    val book = state.flight.book ?: return
    val palette = rememberBookPalette(book.volume.spineColor, book.volume.accentColor)
    var screen by remember { mutableStateOf(IntSize.Zero) }
    BackHandler { if (state.cancel()) onCancelReader() }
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
            if (screen != IntSize.Zero) ClosedBook(book, state, screen)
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
        scaleX = scale
        scaleY = scale
        cameraDistance = CAMERA_DISTANCE
        rotationY = 90f * state.opened.value * if (isRight) 1 else -1
        // Sin un sitio del que salir, aparece en el centro.
        alpha =
            if (state.placeBounds == null) {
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
    val from = placeBounds ?: centerRect(screen, width = CENTER_WIDTH * 0.8f)
    val near = lerp(from, centerRect(screen, CENTER_WIDTH), centered.value)
    return lerp(near, screen.toRect(), grown.value)
}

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
