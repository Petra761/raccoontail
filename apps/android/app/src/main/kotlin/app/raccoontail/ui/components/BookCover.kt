package app.raccoontail.ui.components

import android.graphics.BitmapFactory
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Las portadas se guardan grandes. A este tamaño basta la cuarta parte de cada lado. */
private const val SHRINK_BY = 4

/**
 * Portada pequeña de un libro. Mientras carga, o si no tiene, se ve un rectángulo. No se
 * describe a TalkBack: el título siempre está al lado.
 */
@Composable
fun BookCover(path: String?, modifier: Modifier = Modifier) {
    val image by produceState<ImageBitmap?>(initialValue = null, path) {
        value = path?.let { loadCover(it) }
    }
    Box(
        modifier
            .size(width = 48.dp, height = 72.dp)
            .clip(MaterialTheme.shapes.extraSmall)
            .background(MaterialTheme.colorScheme.surfaceContainerHighest)
    ) {
        image?.let {
            Image(
                bitmap = it,
                contentDescription = null,
                modifier = Modifier.fillMaxSize(),
                contentScale = ContentScale.Crop
            )
        }
    }
}

private suspend fun loadCover(path: String): ImageBitmap? = withContext(Dispatchers.IO) {
    val options = BitmapFactory.Options().apply { inSampleSize = SHRINK_BY }
    BitmapFactory.decodeFile(path, options)?.asImageBitmap()
}
