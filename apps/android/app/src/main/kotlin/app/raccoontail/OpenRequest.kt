package app.raccoontail

import android.content.ContentResolver
import android.content.Intent
import android.net.Uri
import app.raccoontail.data.voice.VoiceContract

/** Qué libro pidieron abrir desde fuera de la app. */
sealed interface OpenRequest {
    /** Un archivo elegido en otra app con "Abrir con". */
    data class Book(val uri: String) : OpenRequest

    /** El que lee la voz: se tocó su notificación. */
    data object VoiceBook : OpenRequest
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

/**
 * Entiende la petición con la que se abrió la app. Es `null` si no pide ningún libro.
 *
 * Cualquier app puede enviarla, así que solo se aceptan archivos compartidos por Android
 * (`content://`): con otra dirección se podrían señalar los archivos privados de esta app. La
 * petición de la voz no dice qué libro abrir: es siempre el que la voz tiene guardado.
 */
fun openRequest(action: String?, address: String?): OpenRequest? = when (action) {
    VoiceContract.ACTION_OPEN_READER -> OpenRequest.VoiceBook

    Intent.ACTION_VIEW ->
        address
            ?.takeIf { it.startsWith("${ContentResolver.SCHEME_CONTENT}://") }
            ?.let(OpenRequest::Book)

    else -> null
}
