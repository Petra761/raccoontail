package app.raccoontail.voice

import app.raccoontail.data.reading.ReadingPositionRepository
import app.raccoontail.data.reading.ReadingStatusRepository
import app.raccoontail.domain.ActiveReadingTimer
import kotlin.time.Duration
import kotlin.time.TimeSource
import org.readium.r2.shared.publication.Locator

/** Guarda por dónde va la voz y cuánto ha leído. */
internal class VoiceProgressSaver(
    private val positions: ReadingPositionRepository,
    private val statuses: ReadingStatusRepository,
    timeSource: TimeSource
) {
    private val timer = ActiveReadingTimer(timeSource)
    private var lastSaved: Pair<String, Locator>? = null

    /** La voz empieza una frase o sigue tras una pausa. */
    fun onSentence() = timer.onTurned()

    fun onPaused() = timer.onPaused()

    /**
     * La posición se guarda solo si avanzó. Guardar otra vez la misma frase, por ejemplo al
     * detener una voz que ya estaba en pausa, haría pasar ese libro por el leído más
     * recientemente.
     */
    suspend fun save(bookUri: String, sentence: Locator) {
        val current = bookUri to sentence
        if (current != lastSaved) {
            positions.saveVoicePosition(bookUri, sentence)
            lastSaved = current
        }
        val time = timer.take()
        if (time > Duration.ZERO) statuses.addActiveReading(bookUri, time)
    }

    /** La voz llegó al final del libro. */
    suspend fun finish(bookUri: String) = statuses.finishReading(bookUri)
}
