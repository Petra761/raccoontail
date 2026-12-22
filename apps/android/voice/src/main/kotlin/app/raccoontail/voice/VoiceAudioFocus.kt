package app.raccoontail.voice

import android.content.Context
import android.media.AudioAttributes
import android.media.AudioFocusRequest
import android.media.AudioManager
import androidx.core.content.getSystemService

/**
 * Turno para usar el audio del celular. Android avisa cuando otra app lo necesita: una
 * llamada, el asistente o música. Readium 3.4.0 ignora las interrupciones breves y
 * seguiría hablando durante una llamada.
 */
internal class VoiceAudioFocus(
    context: Context,
    private val onPause: () -> Unit,
    private val onResume: () -> Unit
) {
    private val audioManager = checkNotNull(context.getSystemService<AudioManager>())

    /** La voz sonaba cuando la interrumpieron: debe seguir al terminar. */
    private var resumeLater = false

    private val request =
        AudioFocusRequest
            .Builder(AudioManager.AUDIOFOCUS_GAIN)
            .setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(AudioAttributes.USAGE_MEDIA)
                    .setContentType(AudioAttributes.CONTENT_TYPE_SPEECH)
                    .build()
            )
            // Una voz a bajo volumen no se entiende: mejor pausar que bajarla.
            .setWillPauseWhenDucked(true)
            .setOnAudioFocusChangeListener(::onFocusChange)
            .build()

    /** Pide el turno. Es `false` si no se puede, por ejemplo durante una llamada. */
    fun request(): Boolean {
        resumeLater = false
        return audioManager.requestAudioFocus(request) == AudioManager.AUDIOFOCUS_REQUEST_GRANTED
    }

    /** Lo devuelve: la voz se pausó o se detuvo a propósito. */
    fun abandon() {
        resumeLater = false
        audioManager.abandonAudioFocusRequest(request)
    }

    private fun onFocusChange(change: Int) {
        when (change) {
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT,
            AudioManager.AUDIOFOCUS_LOSS_TRANSIENT_CAN_DUCK -> {
                resumeLater = true
                onPause()
            }

            AudioManager.AUDIOFOCUS_GAIN ->
                if (resumeLater) {
                    resumeLater = false
                    onResume()
                }

            // Otra app empezó a sonar y se queda con el audio.
            AudioManager.AUDIOFOCUS_LOSS -> {
                abandon()
                onPause()
            }
        }
    }
}
