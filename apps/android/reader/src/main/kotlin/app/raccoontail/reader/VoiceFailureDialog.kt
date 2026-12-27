package app.raccoontail.reader

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.speech.tts.TextToSpeech
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import app.raccoontail.data.voice.VoiceError
import app.raccoontail.design.ObiButton
import app.raccoontail.design.PaperButton
import app.raccoontail.design.PaperDialog
import java.util.Locale

/** Ajustes de voz de Android. No tiene nombre público, pero existe desde Android 4. */
private const val TTS_SETTINGS = "com.android.settings.TTS_SETTINGS"

/** Explica por qué no se puede escuchar el libro. Incluye "Voz no disponible" (V27). */
@Composable
internal fun VoiceFailureDialog(failure: VoiceFailure, onRetry: () -> Unit, onClose: () -> Unit) {
    val context = LocalContext.current
    when (failure.error) {
        VoiceError.MISSING_VOICE -> {
            val locale = LocalConfiguration.current.locales[0]
            val language =
                Locale.forLanguageTag(failure.language.orEmpty()).getDisplayLanguage(locale)
            FailureDialog(
                title = stringResource(R.string.reader_voice_missing_title, language),
                text = stringResource(R.string.reader_voice_missing_text, language),
                action = stringResource(R.string.reader_voice_install),
                onAction = {
                    onClose()
                    context.openVoiceInstaller()
                },
                onClose = onClose
            )
        }

        VoiceError.NO_TEXT ->
            FailureDialog(
                title = stringResource(R.string.reader_voice_failed_title),
                text = stringResource(R.string.reader_voice_no_text),
                onClose = onClose
            )

        VoiceError.FAILED ->
            FailureDialog(
                title = stringResource(R.string.reader_voice_failed_title),
                text = stringResource(R.string.reader_voice_failed_text),
                action = stringResource(R.string.reader_voice_retry),
                onAction = onRetry,
                onClose = onClose
            )
    }
}

@Composable
private fun FailureDialog(
    title: String,
    text: String,
    onClose: () -> Unit,
    action: String? = null,
    onAction: () -> Unit = {}
) {
    PaperDialog(
        title = title,
        onDismiss = onClose,
        buttons = {
            if (action != null) {
                ObiButton(action, onClick = onAction, modifier = Modifier.fillMaxWidth())
            }
            PaperButton(
                text = stringResource(R.string.reader_close),
                onClick = onClose,
                modifier = Modifier.fillMaxWidth()
            )
        }
    ) {
        Text(text = text, style = MaterialTheme.typography.bodyLarge)
    }
}

/** Abre la descarga de voces del motor o, si no la tiene, los ajustes de voz. */
private fun Context.openVoiceInstaller() {
    for (action in listOf(TextToSpeech.Engine.ACTION_INSTALL_TTS_DATA, TTS_SETTINGS)) {
        try {
            startActivity(Intent(action))
            return
        } catch (_: ActivityNotFoundException) {
            // Se prueba con la siguiente.
        }
    }
}
