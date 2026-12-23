package app.raccoontail.main

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.ui.platform.LocalContext

private const val EPUB_MEDIA_TYPE = "application/epub+zip"

/**
 * Prepara el selector de archivos de Android para elegir un EPUB. Devuelve la función
 * que lo abre; [onBookPicked] recibe la dirección del archivo elegido.
 */
@Composable
fun rememberBookPicker(onBookPicked: (bookUri: String) -> Unit): () -> Unit {
    val contentResolver = LocalContext.current.contentResolver
    val launcher =
        rememberLauncherForActivityResult(ActivityResultContracts.OpenDocument()) { uri ->
            // Es null si se cerró el selector sin elegir nada.
            if (uri == null) return@rememberLauncherForActivityResult
            contentResolver.keepReadPermission(uri)
            onBookPicked(uri.toString())
        }
    return { launcher.launch(arrayOf(EPUB_MEDIA_TYPE)) }
}

/** Pide conservar el permiso para leer el archivo: si no, se pierde al cerrar la app. */
fun ContentResolver.keepReadPermission(uri: Uri) {
    try {
        takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
    } catch (_: SecurityException) {
        // Algunas apps de archivos no dan permiso duradero. El libro se puede leer ahora,
        // pero habrá que volver a elegirlo la próxima vez.
    }
}
