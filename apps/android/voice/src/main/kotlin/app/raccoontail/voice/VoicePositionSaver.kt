package app.raccoontail.voice

import app.raccoontail.data.reading.ReadingPositionRepository
import org.readium.r2.shared.publication.Locator

/**
 * Guarda por dónde va la voz, solo si avanzó. Guardar otra vez la misma frase, por ejemplo
 * al detener una voz que ya estaba en pausa, haría pasar ese libro por el leído más
 * recientemente.
 */
internal class VoicePositionSaver(private val positions: ReadingPositionRepository) {
    private var lastSaved: Pair<String, Locator>? = null

    suspend fun save(bookUri: String, sentence: Locator) {
        val current = bookUri to sentence
        if (current == lastSaved) return
        positions.savePosition(bookUri, sentence)
        lastSaved = current
    }
}
