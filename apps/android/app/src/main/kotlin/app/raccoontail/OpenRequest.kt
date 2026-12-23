package app.raccoontail

import android.content.ContentResolver
import android.content.Intent
import app.raccoontail.data.voice.VoiceContract

/** Qué libro pidieron abrir desde fuera de la app. */
sealed interface OpenRequest {
    /** Un archivo elegido en otra app con "Abrir con". */
    data class Book(val uri: String) : OpenRequest

    /** El que lee la voz: se tocó su notificación. */
    data object VoiceBook : OpenRequest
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
