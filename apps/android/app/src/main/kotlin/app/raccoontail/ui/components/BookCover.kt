package app.raccoontail.ui.components

import android.content.res.Configuration
import android.graphics.Bitmap
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.TextAutoSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.raccoontail.design.COVER_RATIO
import app.raccoontail.design.theme.Paper
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.design.theme.TintaInk
import app.raccoontail.design.theme.TitleFont
import coil3.compose.AsyncImage
import coil3.request.ImageRequest
import coil3.request.allowHardware
import coil3.toBitmap
import java.io.File

/** Ancho de las portadas pequeñas, las que van al lado de un texto. */
val SmallCoverWidth = 48.dp

/** Las esquinas del lado del lomo casi no se redondean. */
private val CoverShape = RoundedCornerShape(2.dp, 4.dp, 4.dp, 2.dp)

/**
 * Portada de un libro. El ancho lo pone [modifier]; el alto sale de él.
 *
 * Si no tiene portada, o no se puede abrir, se ve [title] sobre crema o, sin título, un
 * rectángulo. No se describe a TalkBack: lo hace quien la usa.
 */
@Composable
fun BookCover(path: String?, modifier: Modifier = Modifier, title: String? = null) =
    CoverImage(path, modifier, title)

/**
 * Lo mismo que [BookCover], también para una imagen de internet.
 *
 * @param source la ruta de un archivo o una dirección web.
 * @param onImage recibe la imagen cuando ya se ve, para leer sus colores.
 */
@Composable
internal fun CoverImage(
    source: String?,
    modifier: Modifier = Modifier,
    title: String? = null,
    onImage: ((Bitmap) -> Unit)? = null
) {
    var hasImage by remember(source) { mutableStateOf(source != null) }
    val showTitle = !hasImage && title != null
    Box(
        modifier =
            modifier
                .aspectRatio(COVER_RATIO)
                .clip(CoverShape)
                .background(
                    if (showTitle) Paper else MaterialTheme.colorScheme.surfaceContainerHighest
                ),
        contentAlignment = Alignment.Center
    ) {
        if (showTitle) {
            Text(
                text = title,
                modifier = Modifier.clearAndSetSemantics {}.padding(4.dp),
                color = TintaInk,
                autoSize = TextAutoSize.StepBased(minFontSize = 8.sp, maxFontSize = 16.sp),
                fontFamily = TitleFont,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                overflow = TextOverflow.Ellipsis
            )
        } else if (source != null) {
            val context = LocalContext.current
            val readsColors = onImage != null
            // Coil las carga del tamaño en que se ven y recuerda las últimas. Mientras carga una,
            // enseña la que recuerde de otro tamaño.
            val request =
                remember(source, readsColors) {
                    ImageRequest
                        .Builder(context)
                        .data(if (source.startsWith("/")) File(source) else source)
                        .memoryCacheKey(source)
                        .placeholderMemoryCacheKey(source)
                        // Las que se guardan en la memoria de la pantalla no se pueden leer.
                        .allowHardware(!readsColors)
                        .build()
                }
            AsyncImage(
                model = request,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                onSuccess = { onImage?.invoke(it.result.image.toBitmap()) },
                onError = { hasImage = false },
                contentScale = ContentScale.Crop
            )
        }
    }
}

@Preview(name = "Claro", locale = "es")
@Preview(name = "Oscuro", locale = "es", uiMode = Configuration.UI_MODE_NIGHT_YES)
@Composable
private fun BookCoverPreview() {
    RaccoonTailTheme {
        Surface {
            Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                BookCover(null, Modifier.width(SmallCoverWidth))
                BookCover(null, Modifier.width(62.dp), title = "Serie de ejemplo con nombre largo")
                BookCover(null, Modifier.width(122.dp), title = "Serie de ejemplo")
            }
        }
    }
}
