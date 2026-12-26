package app.raccoontail.ui.components

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp

/** Espacio entre la portada y su borde, por cada lado. */
val SelectableCoverPadding = 6.dp

/** Una portada entre varias para elegir. La elegida lleva un borde grueso. */
@Composable
fun SelectableCover(path: String?, isSelected: Boolean, coverWidth: Dp) {
    Surface(
        shape = MaterialTheme.shapes.small,
        color = Color.Transparent,
        border = if (isSelected) BorderStroke(3.dp, MaterialTheme.colorScheme.primary) else null
    ) {
        BookCover(path, Modifier.padding(SelectableCoverPadding).width(coverWidth))
    }
}
