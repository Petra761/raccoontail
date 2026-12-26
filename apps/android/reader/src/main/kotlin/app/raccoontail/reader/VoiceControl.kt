package app.raccoontail.reader

import android.content.ComponentName
import android.content.Context
import android.os.Bundle
import androidx.core.content.ContextCompat
import androidx.core.os.bundleOf
import androidx.media3.common.Player
import androidx.media3.session.MediaController
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionToken
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.voice.VoiceContract
import app.raccoontail.data.voice.VoiceError
import app.raccoontail.data.voice.VoiceServiceComponent
import app.raccoontail.data.voice.nextVoiceSpeed
import dagger.hilt.android.qualifiers.ApplicationContext
import java.util.concurrent.CancellationException
import java.util.concurrent.ExecutionException
import javax.inject.Inject
import kotlinx.coroutines.channels.BufferOverflow
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import org.readium.r2.shared.publication.Locator

/** Qué está haciendo la voz. */
data class VoiceState(
    /** Libro que lee, o `null` si está detenida. */
    val bookUri: String? = null,
    /** Frase que lee. */
    val sentence: Locator? = null,
    /** Se está preparando: aún no suena. */
    val loading: Boolean = false,
    val playing: Boolean = false,
    val speed: Float = 1f
)

/** La voz se apagó sin que nadie lo pidiera. */
data class VoiceFailure(
    val error: VoiceError,
    /** Con [VoiceError.MISSING_VOICE]: código del idioma que falta ("en"). */
    val language: String? = null
)

/** Manejo de la voz desde la app: lo usan el lector y el mini reproductor. */
interface VoiceControl {
    val state: StateFlow<VoiceState>
    val failures: Flow<VoiceFailure>

    /** Lee [bookUri] desde [from], o desde el principio. */
    fun open(bookUri: String, from: Locator?)

    fun playPause()

    fun nextSpeed()

    fun stop()

    /** Deja de manejarla. La voz sigue sonando. */
    fun disconnect()
}

/** Se conecta con [service] mediante Media3, igual que lo hace la notificación. */
internal class MediaVoiceControl @Inject constructor(
    @ApplicationContext context: Context,
    @VoiceServiceComponent service: ComponentName
) : VoiceControl {
    override val state = MutableStateFlow(VoiceState())
    override val failures =
        MutableSharedFlow<VoiceFailure>(
            extraBufferCapacity = 1,
            onBufferOverflow = BufferOverflow.DROP_OLDEST
        )

    private val listener =
        object : MediaController.Listener, Player.Listener {
            override fun onExtrasChanged(controller: MediaController, extras: Bundle) {
                refresh(controller)
                extras.toFailure()?.let(failures::tryEmit)
            }

            override fun onEvents(player: Player, events: Player.Events) = refresh(player)
        }

    private val connection =
        MediaController
            .Builder(context, SessionToken(context, service))
            .setListener(listener)
            .buildAsync()

    init {
        connection.addListener(
            {
                val controller = controller() ?: return@addListener
                controller.addListener(listener)
                refresh(controller)
            },
            ContextCompat.getMainExecutor(context)
        )
    }

    override fun open(bookUri: String, from: Locator?) {
        val args =
            bundleOf(
                VoiceContract.ARG_BOOK_URI to bookUri,
                VoiceContract.ARG_LOCATOR to from?.toJSON()?.toString()
            )
        controller()?.sendCustomCommand(
            SessionCommand(VoiceContract.COMMAND_OPEN, Bundle.EMPTY),
            args
        )
    }

    override fun playPause() {
        controller()?.let { if (it.playWhenReady) it.pause() else it.play() }
    }

    override fun nextSpeed() {
        controller()?.let { it.setPlaybackSpeed(nextVoiceSpeed(it.playbackParameters.speed)) }
    }

    override fun stop() {
        controller()?.stop()
    }

    override fun disconnect() = MediaController.releaseFuture(connection)

    /** El control, cuando la conexión ya está lista. */
    private fun controller(): MediaController? {
        if (!connection.isDone) return null
        return try {
            connection.get()
        } catch (_: ExecutionException) {
            null
        } catch (_: CancellationException) {
            null
        }
    }

    private fun refresh(player: Player) {
        val extras = (player as MediaController).sessionExtras
        state.value =
            VoiceState(
                bookUri = extras.getString(VoiceContract.EXTRA_BOOK_URI),
                sentence = extras.getString(VoiceContract.EXTRA_LOCATOR)?.toLocator(),
                loading = player.playbackState == Player.STATE_BUFFERING,
                playing = player.playWhenReady,
                speed = player.playbackParameters.speed
            )
    }

    private fun Bundle.toFailure(): VoiceFailure? {
        val name = getString(VoiceContract.EXTRA_ERROR) ?: return null
        return VoiceFailure(
            error = VoiceError.entries.firstOrNull { it.name == name } ?: VoiceError.FAILED,
            language = getString(VoiceContract.EXTRA_MISSING_LANGUAGE)
        )
    }
}
