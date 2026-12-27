package app.raccoontail.player

import app.raccoontail.reader.VoiceControl
import app.raccoontail.reader.VoiceFailure
import app.raccoontail.reader.VoiceState
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import org.readium.r2.shared.publication.Locator

/** Voz de mentira: la prueba decide qué está leyendo. */
internal class FakeVoiceControl : VoiceControl {
    override val state = MutableStateFlow(VoiceState())
    override val failures = MutableSharedFlow<VoiceFailure>()

    /** Cuántas veces se le pidió parar. */
    var stops = 0

    /** Con `false` no se entera de que hay que parar. */
    var stopsWhenAsked = true

    override fun open(bookUri: String, from: Locator?) = Unit

    override fun playPause() = Unit

    override fun nextSpeed() = Unit

    override fun stop() {
        stops++
        if (stopsWhenAsked) state.value = VoiceState()
    }

    override fun disconnect() = Unit
}
