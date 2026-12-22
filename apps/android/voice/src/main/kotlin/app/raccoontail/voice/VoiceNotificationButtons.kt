package app.raccoontail.voice

import android.content.Context
import android.icu.text.NumberFormat
import android.os.Bundle
import androidx.annotation.DrawableRes
import androidx.annotation.OptIn
import androidx.media3.common.util.UnstableApi
import androidx.media3.session.CommandButton
import androidx.media3.session.SessionCommand

/** Pasa a la velocidad siguiente. */
internal val NEXT_SPEED_COMMAND = SessionCommand("app.raccoontail.voice.NEXT_SPEED", Bundle.EMPTY)

/** Apaga la voz. */
internal val STOP_COMMAND = SessionCommand("app.raccoontail.voice.STOP", Bundle.EMPTY)

/**
 * Botones de la notificación, además de pausa y los saltos de frase, que Android pone
 * por su cuenta. El de velocidad muestra la actual.
 */
@OptIn(UnstableApi::class)
internal fun notificationButtons(context: Context, speed: Float): List<CommandButton> {
    val speedText = NumberFormat.getInstance().format(speed.toDouble())
    return listOf(
        CommandButton
            .Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(speedIcon(speed))
            .setDisplayName(context.getString(R.string.voice_speed, speedText))
            .setSessionCommand(NEXT_SPEED_COMMAND)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build(),
        CommandButton
            .Builder(CommandButton.ICON_UNDEFINED)
            .setCustomIconResId(R.drawable.voice_ic_stop)
            .setDisplayName(context.getString(R.string.voice_stop))
            .setSessionCommand(STOP_COMMAND)
            .setSlots(CommandButton.SLOT_OVERFLOW)
            .build()
    )
}

@DrawableRes
private fun speedIcon(speed: Float): Int = when (speed) {
    0.75f -> R.drawable.voice_ic_speed_0_75
    1.25f -> R.drawable.voice_ic_speed_1_25
    1.5f -> R.drawable.voice_ic_speed_1_5
    2f -> R.drawable.voice_ic_speed_2
    else -> R.drawable.voice_ic_speed_1
}
