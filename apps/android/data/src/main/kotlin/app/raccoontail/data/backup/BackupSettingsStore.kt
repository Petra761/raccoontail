package app.raccoontail.data.backup

import app.raccoontail.data.reading.PageBackground
import app.raccoontail.data.reading.ReaderFont
import app.raccoontail.data.reading.ReaderSettings
import app.raccoontail.data.reading.ReaderSettingsRepository
import app.raccoontail.data.series.ShelfSettingsRepository
import app.raccoontail.data.series.ShelfView
import app.raccoontail.data.voice.VOICE_SPEEDS
import app.raccoontail.data.voice.VoiceSettingsRepository
import app.raccoontail.domain.ShelfOrder
import app.raccoontail.domain.backup.BackupSettings
import javax.inject.Inject
import kotlinx.coroutines.flow.first

/** Junta los ajustes del lector, la voz y el estante, que se guardan por separado. */
class BackupSettingsStore @Inject constructor(
    private val reader: ReaderSettingsRepository,
    private val voice: VoiceSettingsRepository,
    private val shelf: ShelfSettingsRepository
) {
    suspend fun read(): BackupSettings {
        val reading = reader.settings.first()
        val shown = shelf.settings.first()
        return BackupSettings(
            font = reading.font.name,
            fontSize = reading.fontSize,
            lineHeight = reading.lineHeight,
            margins = reading.margins,
            pageBackground = reading.background.name,
            scroll = reading.scroll,
            voiceSpeed = voice.speed(),
            shelfView = shown.view.name,
            shelfOrder = shown.order.name,
            showSpines = shown.showSpines
        )
    }

    /** Pone los de [settings]. Lo que falta o ya no se ofrece se queda como estaba. */
    suspend fun apply(settings: BackupSettings) {
        reader.update { it.with(settings) }
        settings.voiceSpeed?.takeIf { it in VOICE_SPEEDS }?.let { voice.saveSpeed(it) }
        ShelfView.entries.find { it.name == settings.shelfView }?.let { shelf.setView(it) }
        ShelfOrder.entries.find { it.name == settings.shelfOrder }?.let { shelf.setOrder(it) }
        settings.showSpines?.let { shelf.setShowSpines(it) }
    }

    private fun ReaderSettings.with(settings: BackupSettings) = copy(
        font = ReaderFont.entries.find { it.name == settings.font } ?: font,
        fontSize = settings.fontSize?.takeIf { it in ReaderSettings.FONT_SIZES } ?: fontSize,
        // Sin valor es el del libro, y también se eligió.
        lineHeight = settings.lineHeight?.takeIf { it in ReaderSettings.LINE_HEIGHTS },
        margins = settings.margins?.takeIf { it in ReaderSettings.MARGINS } ?: margins,
        background =
            PageBackground.entries.find { it.name == settings.pageBackground } ?: background,
        scroll = settings.scroll ?: scroll
    )
}
