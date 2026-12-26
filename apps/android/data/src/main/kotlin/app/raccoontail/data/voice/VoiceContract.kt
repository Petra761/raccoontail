package app.raccoontail.data.voice

import javax.inject.Qualifier

/**
 * Nombres de los mensajes entre el lector y el servicio de voz. Están aquí porque
 * ninguno de los dos módulos conoce al otro: se hablan con el control de Media3, que
 * ya trae pausa, velocidad y detener. Esto es lo que Media3 no trae.
 */
object VoiceContract {
    /** Orden: leer el libro [ARG_BOOK_URI] desde [ARG_LOCATOR]. */
    const val COMMAND_OPEN = "app.raccoontail.voice.OPEN"
    const val ARG_BOOK_URI = "book_uri"

    /** Punto del libro, como texto JSON de Readium. Si falta, desde el principio. */
    const val ARG_LOCATOR = "locator"

    /** Dato que publica el servicio: qué libro lee. Falta si la voz está detenida. */
    const val EXTRA_BOOK_URI = "book_uri"

    /** Dato que publica el servicio: la frase que se lee, como texto JSON de Readium. */
    const val EXTRA_LOCATOR = "locator"

    /** Dato que publica el servicio: nombre de un [VoiceError]. */
    const val EXTRA_ERROR = "error"

    /** Con [VoiceError.MISSING_VOICE]: código del idioma que falta ("en"). */
    const val EXTRA_MISSING_LANGUAGE = "missing_language"

    /** Acción con la que la notificación pide abrir el libro que se lee. */
    const val ACTION_OPEN_READER = "app.raccoontail.action.OPEN_VOICE_BOOK"
}

/**
 * Marca cuál es el servicio que lee en voz alta. Lo indica el módulo app, el único que
 * conoce a la vez al lector y a la voz.
 */
@Qualifier
annotation class VoiceServiceComponent

/** Por qué se detuvo la voz sin que nadie lo pidiera. */
enum class VoiceError {
    /** El celular no tiene instalada la voz del idioma del libro. */
    MISSING_VOICE,

    /** El libro no tiene texto que leer: por ejemplo, solo imágenes. */
    NO_TEXT,

    /** Cualquier otro fallo del motor de voz o del archivo. */
    FAILED
}
