package app.raccoontail.ui.components

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.style.TextAlign

/**
 * Nombre de un archivo, tal como está en la carpeta. Su letra lo distingue de un título. No se
 * corta: el tomo suele ir al final.
 */
@Composable
fun FileName(name: String, modifier: Modifier = Modifier, textAlign: TextAlign? = null) {
    Text(
        text = name,
        modifier = modifier,
        style = MaterialTheme.typography.bodySmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        fontFamily = FontFamily.Monospace,
        textAlign = textAlign
    )
}
