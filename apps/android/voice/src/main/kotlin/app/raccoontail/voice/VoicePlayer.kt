package app.raccoontail.voice

import android.os.Looper
import androidx.annotation.OptIn
import androidx.media3.common.MediaItem
import androidx.media3.common.MediaMetadata
import androidx.media3.common.PlaybackParameters
import androidx.media3.common.Player
import androidx.media3.common.SimpleBasePlayer
import androidx.media3.common.util.UnstableApi
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture

/** Lo que la notificación y el lector saben de la voz en cada momento. */
internal data class VoicePlayback(
    /** Libro que se lee, o `null` si la voz está detenida. */
    val bookUri: String? = null,
    /** Capítulo, título del libro y portada. */
    val metadata: MediaMetadata = MediaMetadata.EMPTY,
    /** El libro o el motor de voz aún se están preparando. */
    val loading: Boolean = false,
    val playing: Boolean = false,
    val speed: Float = 1f
)

/** Órdenes que llegan del lector, la notificación, el bloqueo o los audífonos. */
internal interface VoiceCommands {
    fun play()

    fun pause()

    fun previousSentence()

    fun nextSentence()

    fun setSpeed(speed: Float)

    fun stop()
}

/**
 * Presenta la voz a Android como si fuera un reproductor de audio, para tener los
 * controles de la notificación y del bloqueo. No lee nada: muestra [playback] y pasa
 * las órdenes a [commands].
 *
 * Readium trae uno propio, pero no ofrece los saltos de frase ni avisa del cambio de
 * capítulo.
 */
@OptIn(UnstableApi::class)
internal class VoicePlayer(private val commands: VoiceCommands) :
    SimpleBasePlayer(Looper.getMainLooper()) {
    var playback = VoicePlayback()
        set(value) {
            field = value
            invalidateState()
        }

    override fun getState(): State {
        val state =
            State
                .Builder()
                .setAvailableCommands(AVAILABLE_COMMANDS)
                .setPlaybackParameters(PlaybackParameters(playback.speed))
        val bookUri = playback.bookUri ?: return state.build()

        // El libro es un solo elemento sin duración: así no aparece barra de progreso.
        val book =
            MediaItemData
                .Builder(bookUri)
                .setMediaItem(MediaItem.Builder().setMediaId(bookUri).build())
                .setMediaMetadata(playback.metadata)
                .build()
        return state
            .setPlaylist(listOf(book))
            .setPlaybackState(if (playback.loading) STATE_BUFFERING else STATE_READY)
            .setPlayWhenReady(playback.playing, PLAY_WHEN_READY_CHANGE_REASON_USER_REQUEST)
            .setContentPositionMs(PositionSupplier.ZERO)
            .build()
    }

    override fun handleSetPlayWhenReady(playWhenReady: Boolean): ListenableFuture<*> = done {
        if (playWhenReady) commands.play() else commands.pause()
    }

    /** "Anterior" y "siguiente" saltan de frase. */
    override fun handleSeek(
        mediaItemIndex: Int,
        positionMs: Long,
        seekCommand: Int
    ): ListenableFuture<*> = done {
        if (seekCommand == COMMAND_SEEK_TO_PREVIOUS) commands.previousSentence()
        if (seekCommand == COMMAND_SEEK_TO_NEXT) commands.nextSentence()
    }

    override fun handleSetPlaybackParameters(
        playbackParameters: PlaybackParameters
    ): ListenableFuture<*> = done { commands.setSpeed(playbackParameters.speed) }

    override fun handleStop(): ListenableFuture<*> = done { commands.stop() }

    /** Las órdenes se atienden al momento: no hay nada que esperar. */
    private fun done(command: () -> Unit): ListenableFuture<*> {
        command()
        return Futures.immediateVoidFuture()
    }

    private companion object {
        val AVAILABLE_COMMANDS: Player.Commands =
            Player.Commands
                .Builder()
                .addAll(
                    COMMAND_PLAY_PAUSE,
                    COMMAND_STOP,
                    COMMAND_SEEK_TO_PREVIOUS,
                    COMMAND_SEEK_TO_NEXT,
                    COMMAND_SET_SPEED_AND_PITCH,
                    COMMAND_GET_CURRENT_MEDIA_ITEM,
                    COMMAND_GET_TIMELINE,
                    COMMAND_GET_METADATA
                ).build()
    }
}
