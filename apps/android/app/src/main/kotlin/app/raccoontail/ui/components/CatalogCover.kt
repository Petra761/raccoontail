package app.raccoontail.ui.components

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import app.raccoontail.data.catalog.SavedWork
import coil3.compose.AsyncImage

/**
 * Portada pequeña de una obra del catálogo, como [BookCover]. Si no está guardada en el
 * celular se ve desde internet.
 */
@Composable
fun CatalogCover(saved: SavedWork, modifier: Modifier = Modifier) {
    if (saved.coverPath != null) {
        BookCover(saved.coverPath, modifier.width(SmallCoverWidth))
        return
    }
    AsyncImage(
        model = saved.work.coverUrl,
        contentDescription = null,
        modifier =
            modifier
                .size(width = 48.dp, height = 72.dp)
                .clip(MaterialTheme.shapes.extraSmall)
                .background(MaterialTheme.colorScheme.surfaceContainerHighest),
        contentScale = ContentScale.Crop
    )
}
