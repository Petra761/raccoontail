package app.raccoontail.ui.components

import android.graphics.Bitmap
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.design.bookEdge

/**
 * Portada de una obra del catálogo, como [BookCover]. Si no está guardada en el celular se ve
 * desde internet.
 *
 * @param onImage ver [CoverImage].
 */
@Composable
fun CatalogCover(
    saved: SavedWork,
    modifier: Modifier = Modifier,
    onImage: ((Bitmap) -> Unit)? = null
) = CoverImage(
    source = saved.coverPath ?: saved.work.coverUrl,
    modifier = modifier.bookEdge(),
    title = saved.work.mainTitle,
    onImage = onImage
)
