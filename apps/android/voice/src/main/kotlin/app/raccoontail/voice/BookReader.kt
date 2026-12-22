package app.raccoontail.voice

import android.app.Application
import androidx.annotation.OptIn
import androidx.core.net.toUri
import androidx.media3.common.AudioAttributes
import androidx.media3.common.C
import androidx.media3.common.util.UnstableApi
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.voice.VoiceError
import java.util.Locale
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.readium.navigator.media.tts.AndroidTtsNavigator
import org.readium.navigator.media.tts.TtsNavigator
import org.readium.navigator.media.tts.TtsNavigatorFactory
import org.readium.navigator.media.tts.android.AndroidTtsEngine
import org.readium.navigator.media.tts.android.AndroidTtsPreferences
import org.readium.r2.shared.ExperimentalReadiumApi
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Language
import org.readium.r2.shared.util.Try
import org.readium.r2.shared.util.getOrElse

/** Por qué no se pudo leer. [language] solo va con [VoiceError.MISSING_VOICE]. */
internal data class VoiceFailure(val error: VoiceError, val language: String? = null)

/** Un libro abierto y listo para leerse en voz alta. Hay que cerrarlo al terminar. */
@kotlin.OptIn(ExperimentalReadiumApi::class)
internal class BookReader private constructor(
    private val publication: Publication,
    private val navigator: AndroidTtsNavigator,
    private val info: BookInfo
) {
    /** Frase que se está leyendo. */
    val sentence: Flow<Locator> =
        navigator.location.map { it.utteranceLocator }.distinctUntilChanged()

    val currentSentence: Locator get() = navigator.location.value.utteranceLocator

    /** Se llegó al final del libro. */
    val ended: Flow<Boolean> =
        navigator.playback.map { it.state is TtsNavigator.State.Ended }.distinctUntilChanged()

    val failure: Flow<VoiceFailure?> =
        navigator.playback
            .map {
                (it.state as? TtsNavigator.State.Failure)?.error?.toVoiceFailure(
                    publication.language()
                )
            }
            .distinctUntilChanged()

    /** Es `false` también cuando Readium pausa solo, al desconectar los audífonos. */
    val playing: Flow<Boolean> = navigator.playback.map { it.playWhenReady }.distinctUntilChanged()

    fun metadataAt(sentence: Locator) = info.metadataAt(sentence.href)

    fun play() = navigator.play()

    fun pause() = navigator.pause()

    fun previousSentence() = navigator.skipToPreviousUtterance()

    fun nextSentence() = navigator.skipToNextUtterance()

    /** Readium repite la frase actual desde el principio con la velocidad nueva. */
    fun setSpeed(speed: Float) =
        navigator.submitPreferences(AndroidTtsPreferences(speed = speed.toDouble()))

    fun close() {
        navigator.close()
        publication.close()
    }

    companion object {
        /** Abre [bookUri] con la voz preparada en [from], sin empezar a leer. */
        suspend fun open(
            application: Application,
            bookOpener: BookOpener,
            bookUri: String,
            from: Locator?,
            speed: Float
        ): Try<BookReader, VoiceFailure> {
            val publication =
                when (val result = bookOpener.open(bookUri.toUri())) {
                    is OpenBookResult.Opened -> result.publication

                    is OpenBookResult.Failed ->
                        return Try.failure(VoiceFailure(VoiceError.FAILED))
                }
            var opened = false
            try {
                val navigator =
                    createNavigator(application, publication, from, speed)
                        .getOrElse { return Try.failure(it) }
                val reader = BookReader(publication, navigator, BookInfo.of(publication))
                opened = true
                return Try.success(reader)
            } finally {
                // También si se cancela a medias, por ejemplo al detener la voz.
                if (!opened) publication.close()
            }
        }

        private suspend fun createNavigator(
            application: Application,
            publication: Publication,
            from: Locator?,
            speed: Float
        ): Try<AndroidTtsNavigator, VoiceFailure> {
            // Aquí se cambia el motor de voz: TtsNavigatorFactory acepta cualquier
            // TtsEngineProvider. Sin indicarlo, usa la voz del sistema.
            val factory =
                TtsNavigatorFactory(application, publication)
                    ?: return Try.failure(VoiceFailure(VoiceError.NO_TEXT))

            val navigator =
                factory
                    .createNavigator(
                        // La orden de detener llega por VoicePlayer, no por aquí.
                        listener =
                            object : TtsNavigator.Listener {
                                override fun onStopRequested() = Unit
                            },
                        initialLocator = from,
                        initialPreferences = AndroidTtsPreferences(speed = speed.toDouble())
                    ).getOrElse { error ->
                        val reason =
                            when (error) {
                                is TtsNavigatorFactory.Error.UnsupportedPublication ->
                                    VoiceError.NO_TEXT

                                is TtsNavigatorFactory.Error.EngineInitialization ->
                                    VoiceError.FAILED
                            }
                        return Try.failure(VoiceFailure(reason))
                    }
            navigator.leaveAudioFocusToUs()

            val language = publication.language()
            if (!navigator.speaks(language)) {
                navigator.close()
                return Try.failure(VoiceFailure(VoiceError.MISSING_VOICE, language.code))
            }
            return Try.success(navigator)
        }

        /** Sin esta comprobación, Android leería el libro con la voz de otro idioma. */
        private fun AndroidTtsNavigator.speaks(language: Language): Boolean =
            // Algunos motores no dan su lista de voces: entonces se intenta leer.
            voices.isEmpty() ||
                voices.any { it.language.locale.language == language.locale.language }

        /**
         * Evita que Readium pida el turno de audio: lo hace [VoiceAudioFocus]. Para él,
         * los sonidos de este tipo no necesitan turno.
         */
        @OptIn(UnstableApi::class)
        private fun AndroidTtsNavigator.leaveAudioFocusToUs() {
            asMedia3Player().setAudioAttributes(
                AudioAttributes
                    .Builder()
                    .setUsage(C.USAGE_VOICE_COMMUNICATION_SIGNALLING)
                    .build(),
                false
            )
        }

        private fun TtsNavigator.Error.toVoiceFailure(bookLanguage: Language) =
            when (val engineError = cause) {
                is AndroidTtsEngine.Error.LanguageMissingData ->
                    VoiceFailure(VoiceError.MISSING_VOICE, engineError.language.code)

                // La voz existe, pero Android aún no la ha descargado.
                is AndroidTtsEngine.Error.NotInstalledYet ->
                    VoiceFailure(VoiceError.MISSING_VOICE, bookLanguage.code)

                else -> VoiceFailure(VoiceError.FAILED)
            }

        /** El idioma que declara el libro o, si no dice ninguno, el del celular. */
        private fun Publication.language() = metadata.language ?: Language(Locale.getDefault())
    }
}
