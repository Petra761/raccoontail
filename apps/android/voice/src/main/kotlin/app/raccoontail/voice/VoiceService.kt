package app.raccoontail.voice

import android.app.PendingIntent
import android.content.Intent
import android.os.Bundle
import android.os.PowerManager
import android.os.Process
import androidx.annotation.OptIn
import androidx.core.content.getSystemService
import androidx.core.os.bundleOf
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.MediaSession
import androidx.media3.session.MediaSessionService
import androidx.media3.session.SessionCommand
import androidx.media3.session.SessionResult
import app.raccoontail.data.book.BookFinder
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.data.voice.VoiceContract
import app.raccoontail.data.voice.VoiceSettingsRepository
import app.raccoontail.data.voice.nextVoiceSpeed
import com.google.common.util.concurrent.Futures
import com.google.common.util.concurrent.ListenableFuture
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeSource
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.FlowPreview
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.debounce
import kotlinx.coroutines.flow.dropWhile
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.launchIn
import kotlinx.coroutines.flow.onEach
import kotlinx.coroutines.flow.sample
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Locator
import org.readium.r2.shared.util.getOrElse

/** Cada cuánto se guarda por dónde va la voz. */
private val SAVE_INTERVAL = 3.seconds

/**
 * Tiempo máximo que se mantiene despierto el procesador sin leer una frase nueva. Si
 * algo falla y nunca se suelta, la batería no se gasta toda la noche.
 */
private val WAKE_LIMIT = 10.minutes

/**
 * Lee el libro en voz alta. Es un servicio en primer plano: sigue con la pantalla
 * apagada o la app cerrada, con una notificación a la vista que Media3 pone y quita.
 *
 * El lector lo maneja a distancia, como la notificación: ver [VoiceContract].
 */
@AndroidEntryPoint
@OptIn(UnstableApi::class)
class VoiceService : MediaSessionService() {
    // Hilt las entrega al crear el servicio.
    @Inject lateinit var positions: ReadingPositionRepository

    @Inject lateinit var statuses: ReadingStatusRepository

    @Inject lateinit var timeSource: TimeSource

    @Inject lateinit var settings: VoiceSettingsRepository

    @Inject lateinit var bookFinder: BookFinder

    @Inject lateinit var bookOpener: BookOpener

    private val scope = MainScope()
    private lateinit var progressSaver: VoiceProgressSaver
    private lateinit var audioFocus: VoiceAudioFocus
    private lateinit var wakeLock: PowerManager.WakeLock
    private lateinit var player: VoicePlayer
    private lateinit var session: MediaSession

    /** Libro que se está leyendo. Es `null` si la voz está detenida o preparándose. */
    private var reader: BookReader? = null

    /** Preparación y seguimiento del libro actual. Se cancela al cambiar o detener. */
    private var readingJob: Job? = null

    override fun onCreate() {
        super.onCreate()
        progressSaver = VoiceProgressSaver(positions, statuses, timeSource)
        audioFocus =
            VoiceAudioFocus(
                context = this,
                onPause = { pauseReading() },
                onResume = { resumeReading() }
            )
        wakeLock =
            checkNotNull(getSystemService<PowerManager>())
                .newWakeLock(PowerManager.PARTIAL_WAKE_LOCK, "raccoontail:voice")
                .apply { setReferenceCounted(false) }
        player = VoicePlayer(Commands())
        session =
            MediaSession
                .Builder(this, player)
                .setCallback(SessionCallback())
                .setSessionActivity(openReaderIntent())
                .setMediaButtonPreferences(notificationButtons(this, player.playback.speed))
                .build()
        scope.launch { showSpeed(settings.speed()) }
    }

    override fun onGetSession(controllerInfo: MediaSession.ControllerInfo): MediaSession = session

    override fun onDestroy() {
        closeReader()
        scope.cancel()
        session.release()
        player.release()
        super.onDestroy()
    }

    /** Empieza a leer [bookUri] desde [from]. Si se leía otra cosa, la cierra antes. */
    private fun open(bookUri: String, from: Locator?) {
        val previousJob = readingJob
        readingJob =
            scope.launch {
                previousJob?.cancel()
                progressSaver.onPaused()
                savePosition()
                closeReader()

                player.playback =
                    VoicePlayback(
                        bookUri = bookUri,
                        loading = true,
                        playing = true,
                        speed = settings.speed()
                    )
                publish(bookUri, from)
                settings.saveBookUri(bookUri)

                // El archivo pudo moverse desde que se guardó esta dirección.
                val readableUri = bookFinder.find(bookUri)
                val newReader =
                    BookReader
                        .open(application, bookOpener, readableUri, from, player.playback.speed)
                        .getOrElse { failure ->
                            stopReading(failure)
                            return@launch
                        }
                reader = newReader
                follow(newReader, bookUri)

                player.playback =
                    player.playback.copy(
                        loading = false,
                        metadata = newReader.metadataAt(newReader.currentSentence)
                    )
                // Pudo pausarse mientras se preparaba.
                if (player.playback.playing) resumeReading()
            }
    }

    /** Mantiene al día la notificación, el lector y la posición guardada. */
    @kotlin.OptIn(FlowPreview::class)
    private fun CoroutineScope.follow(reader: BookReader, bookUri: String) {
        reader.sentence
            .onEach { sentence ->
                player.playback = player.playback.copy(metadata = reader.metadataAt(sentence))
                publish(bookUri, sentence)
                if (player.playback.playing) {
                    progressSaver.onSentence()
                    wakeLock.acquire(WAKE_LIMIT.inWholeMilliseconds)
                }
            }.launchIn(this)

        reader.sentence
            .sample(SAVE_INTERVAL)
            .onEach { savePosition() }
            .launchIn(this)

        // Readium pausa por su cuenta al desconectar los audífonos.
        // Su aviso llega con retraso: sin la espera, pausar y seguir muy rápido se
        // confundiría con esto.
        reader.playing
            .dropWhile { playing -> !playing }
            .debounce(200.milliseconds)
            .onEach { playing -> if (!playing && player.playback.playing) pauseReading() }
            .launchIn(this)

        reader.ended
            .filter { it }
            .onEach { stopReading(finished = true) }
            .launchIn(this)
        reader.failure
            .filterNotNull()
            .onEach { failure -> stopReading(failure) }
            .launchIn(this)
    }

    private fun resumeReading() {
        val reader = reader
        if (reader == null) {
            // Aún se prepara: empezará sola al terminar.
            if (player.playback.loading) player.playback = player.playback.copy(playing = true)
            return
        }
        if (!audioFocus.request()) {
            pauseReading()
            return
        }
        wakeLock.acquire(WAKE_LIMIT.inWholeMilliseconds)
        player.playback = player.playback.copy(playing = true)
        progressSaver.onSentence()
        reader.play()
    }

    private fun pauseReading() {
        player.playback = player.playback.copy(playing = false)
        reader?.pause()
        if (wakeLock.isHeld) wakeLock.release()
        progressSaver.onPaused()
        scope.launch { savePosition() }
    }

    /**
     * Apaga la voz. Con [failure], el lector explica por qué. Con [finished], es que se leyó el
     * libro hasta el final.
     */
    private fun stopReading(failure: VoiceFailure? = null, finished: Boolean = false) {
        val finishedJob = readingJob
        readingJob =
            scope.launch {
                finishedJob?.cancel()
                progressSaver.onPaused()
                // Se guarda antes de avisar: al enterarse, el lector guarda su página.
                savePosition()
                val bookUri = player.playback.bookUri
                if (finished && bookUri != null) progressSaver.finish(bookUri)
                closeReader()
                player.playback = VoicePlayback(speed = player.playback.speed)
                session.setSessionExtras(
                    bundleOf(
                        VoiceContract.EXTRA_ERROR to failure?.error?.name,
                        VoiceContract.EXTRA_MISSING_LANGUAGE to failure?.language
                    )
                )
                stopSelf()
            }
    }

    private fun closeReader() {
        audioFocus.abandon()
        if (wakeLock.isHeld) wakeLock.release()
        reader?.close()
        reader = null
    }

    private suspend fun savePosition() {
        val sentence = reader?.currentSentence ?: return
        val bookUri = player.playback.bookUri ?: return
        withContext(NonCancellable) {
            progressSaver.save(bookUri, sentence)
        }
    }

    private fun showSpeed(speed: Float) {
        player.playback = player.playback.copy(speed = speed)
        session.setMediaButtonPreferences(notificationButtons(this, speed))
    }

    /** Cuenta al lector qué libro y qué frase se leen. */
    private fun publish(bookUri: String, sentence: Locator?) {
        session.setSessionExtras(
            bundleOf(
                VoiceContract.EXTRA_BOOK_URI to bookUri,
                VoiceContract.EXTRA_LOCATOR to sentence?.toJSON()?.toString()
            )
        )
    }

    /** Lo que se abre al tocar la notificación: la app, que lleva al libro. */
    private fun openReaderIntent(): PendingIntent {
        val intent =
            checkNotNull(packageManager.getLaunchIntentForPackage(packageName))
                .setAction(VoiceContract.ACTION_OPEN_READER)
                .addFlags(Intent.FLAG_ACTIVITY_SINGLE_TOP)
        return PendingIntent.getActivity(
            this,
            0,
            intent,
            PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT
        )
    }

    private inner class Commands : VoiceCommands {
        override fun play() = resumeReading()

        override fun pause() {
            // Pausa a propósito: no debe seguir sola al terminar una llamada.
            audioFocus.abandon()
            pauseReading()
        }

        override fun previousSentence() {
            reader?.previousSentence()
        }

        override fun nextSentence() {
            reader?.nextSentence()
        }

        override fun setSpeed(speed: Float) {
            showSpeed(speed)
            reader?.setSpeed(speed)
            scope.launch { settings.saveSpeed(speed) }
        }

        override fun stop() = stopReading()
    }

    private inner class SessionCallback : MediaSession.Callback {
        override fun onConnect(
            session: MediaSession,
            controller: MediaSession.ControllerInfo
        ): MediaSession.ConnectionResult {
            // Se compara el uid, que da Android: el nombre de la app se puede falsear.
            val isOwnApp = controller.uid == Process.myUid()
            // De fuera solo se admite a Android y a lo que el usuario autorizó, como un
            // reloj: ven qué se lee y pueden pausarlo.
            if (!isOwnApp && !controller.isTrusted) return MediaSession.ConnectionResult.reject()

            val commands =
                MediaSession.ConnectionResult.DEFAULT_SESSION_COMMANDS
                    .buildUpon()
                    .add(NEXT_SPEED_COMMAND)
                    .add(STOP_COMMAND)
            // Solo la propia app elige qué archivo se abre.
            if (isOwnApp) {
                commands.add(SessionCommand(VoiceContract.COMMAND_OPEN, Bundle.EMPTY))
            }
            return MediaSession.ConnectionResult
                .AcceptedResultBuilder(session)
                .setAvailableSessionCommands(commands.build())
                .build()
        }

        override fun onCustomCommand(
            session: MediaSession,
            controller: MediaSession.ControllerInfo,
            customCommand: SessionCommand,
            args: Bundle
        ): ListenableFuture<SessionResult> {
            when (customCommand.customAction) {
                VoiceContract.COMMAND_OPEN ->
                    args.getString(VoiceContract.ARG_BOOK_URI)?.let { bookUri ->
                        open(bookUri, args.getString(VoiceContract.ARG_LOCATOR)?.toLocator())
                    }

                NEXT_SPEED_COMMAND.customAction ->
                    player.setPlaybackSpeed(nextVoiceSpeed(player.playback.speed))

                STOP_COMMAND.customAction -> player.stop()
            }
            return Futures.immediateFuture(SessionResult(SessionResult.RESULT_SUCCESS))
        }
    }
}
