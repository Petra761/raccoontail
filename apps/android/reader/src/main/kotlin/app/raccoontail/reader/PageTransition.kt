package app.raccoontail.reader

import android.graphics.Bitmap
import android.graphics.Point
import android.graphics.Rect
import android.os.Handler
import android.os.Looper
import android.view.PixelCopy
import android.view.View
import android.view.Window
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.FastOutSlowInEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Canvas
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect as CircleBounds
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.ClipOp
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.clipPath
import androidx.compose.ui.graphics.drawscope.clipRect
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionOnScreen
import androidx.compose.ui.unit.dp
import androidx.core.graphics.createBitmap
import app.raccoontail.design.LocalBookColors
import kotlin.coroutines.resume
import kotlin.math.hypot
import kotlinx.coroutines.suspendCancellableCoroutine

// Al cambiar la letra, el fondo o el modo de lectura, Readium reparte el texto o vuelve a cargar
// la página, y eso se vería como un parpadeo. Para taparlo se pone encima una foto de la página
// anterior, y se quita poco a poco cuando la nueva ya está lista.

/** Lo que cambió en la página, que decide cómo se enseña. */
internal enum class PageChange(val needsPhoto: Boolean) {
    LETTER(needsPhoto = true),
    PAPER(needsPhoto = true),
    MODE(needsPhoto = true),

    /** El tamaño, el interlineado o los márgenes: lo suaviza la propia página. */
    RULER(needsPhoto = false)
}

/** Dónde está la hoja de apariencia, en píxeles de la pantalla. */
internal class SheetPlace {
    /** Dónde empieza: lo que queda más abajo no se ve. */
    var top = Float.MAX_VALUE

    /** El centro de la muestra de fondo elegida. */
    var paper = Offset.Zero
}

/** La foto que tapa la página, y cuánto se ha quitado ya. */
internal class PageTransition(private val sheet: SheetPlace) {
    private var photo by mutableStateOf<ImageBitmap?>(null)
    private var change by mutableStateOf(PageChange.LETTER)

    /** De 0, tapada, a 1, a la vista. */
    private val progress = Animatable(0f)

    /** Tapa la página con [photo]. Si es `null`, el cambio se verá tal cual. */
    suspend fun cover(change: PageChange, photo: Bitmap?) {
        progress.snapTo(0f)
        this.change = change
        this.photo = photo?.asImageBitmap()
    }

    /** Enseña la página nueva. */
    suspend fun reveal() {
        if (photo == null) return
        progress.animateTo(
            targetValue = 1f,
            animationSpec =
                when (change) {
                    PageChange.LETTER -> tween(380, easing = FastOutSlowInEasing)
                    PageChange.PAPER -> tween(420, easing = CubicBezierEasing(0.3f, 0f, 0.5f, 1f))
                    else -> tween(160)
                }
        )
        clear()
    }

    fun clear() {
        photo = null
    }

    @Composable
    fun Overlay(modifier: Modifier = Modifier) {
        val photo = photo ?: return
        val lineColor = LocalBookColors.current.mark
        var origin by remember { mutableStateOf(Offset.Zero) }
        Canvas(modifier.onGloballyPositioned { origin = it.positionOnScreen() }) {
            val visibleHeight = (sheet.top - origin.y).coerceIn(0f, size.height)
            when (change) {
                // La página se reescribe de arriba abajo, hasta donde empieza la hoja.
                PageChange.LETTER -> {
                    val line = visibleHeight * progress.value
                    clipRect(top = line) { drawImage(photo) }
                    drawRect(lineColor, Offset(0f, line), Size(size.width, 3.dp.toPx()))
                }

                // El papel nuevo sale de su muestra y se extiende. Empieza justo donde acaba la
                // hoja: lo de detrás no se vería.
                PageChange.PAPER -> {
                    val center = sheet.paper - origin
                    val first = (center.y - visibleHeight).coerceAtLeast(0f)
                    val last = hypot(maxOf(center.x, size.width - center.x), center.y)
                    val radius = first + (last - first) * progress.value
                    val circle = Path().apply { addOval(CircleBounds(center, radius)) }
                    clipPath(circle, ClipOp.Difference) { drawImage(photo) }
                }

                else -> drawImage(photo, alpha = 1f - progress.value)
            }
        }
    }
}

/** Su esquina de arriba a la izquierda, en píxeles de la ventana. */
internal fun View.locationInWindow(): Point {
    val corner = IntArray(2).also(::getLocationInWindow)
    return Point(corner[0], corner[1])
}

/** Foto de lo que se ve ahora en esta parte de [window]. Es `null` si Android no pudo hacerla. */
internal suspend fun View.photograph(window: Window): Bitmap? {
    if (width == 0 || height == 0 || !isAttachedToWindow) return null
    val corner = locationInWindow()
    val area = Rect(corner.x, corner.y, corner.x + width, corner.y + height)
    val photo = createBitmap(width, height)
    return suspendCancellableCoroutine { waiting ->
        try {
            PixelCopy.request(
                window,
                area,
                photo,
                { result -> waiting.resume(photo.takeIf { result == PixelCopy.SUCCESS }) },
                Handler(Looper.getMainLooper())
            )
        } catch (_: IllegalArgumentException) {
            // La ventana ya no se está dibujando.
            waiting.resume(null)
        }
    }
}
