package app.raccoontail

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.fragment.app.FragmentActivity
import app.raccoontail.data.voice.VoiceContract
import app.raccoontail.folders.FolderScans
import app.raccoontail.reader.discardRestoredPages
import app.raccoontail.ui.theme.RaccoonTailTheme
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Única actividad de la app: todas las pantallas son de Compose. Es una
 * FragmentActivity porque las páginas del lector de Readium son un fragment.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var folderScans: FolderScans

    /** Se tocó la notificación de la voz: falta abrir el libro que lee. */
    private var openVoiceBook by mutableStateOf(false)

    override fun onCreate(savedInstanceState: Bundle?) {
        discardRestoredPages { super.onCreate(savedInstanceState) }
        // Dibuja la app detrás de la barra de estado y la de navegación, y
        // ajusta solo el color de sus iconos según el tema claro u oscuro.
        enableEdgeToEdge()
        // Sin el velo semitransparente que Android pone en la barra de
        // navegación: el contenido de la app llega hasta el borde.
        window.isNavigationBarContrastEnforced = false
        // Al girar el celular, Android repite la petición: ya se atendió.
        if (savedInstanceState == null) readRequest(intent)
        setContent {
            RaccoonTailTheme {
                RaccoonTailApp(
                    openVoiceBook = openVoiceBook,
                    onVoiceBookOpened = { openVoiceBook = false }
                )
            }
        }
    }

    /** También al volver a la app: es cuando se acaba de copiar un libro. */
    override fun onStart() {
        super.onStart()
        folderScans.onAppOpened()
    }

    /** Llega aquí si la app ya estaba abierta. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readRequest(intent)
    }

    /**
     * La petición no dice qué libro abrir, porque cualquier app puede enviarla: solo se
     * abre el que la voz tiene guardado.
     */
    private fun readRequest(intent: Intent) {
        if (intent.action == VoiceContract.ACTION_OPEN_READER) openVoiceBook = true
    }
}
