package app.raccoontail

import android.content.Intent
import android.os.Bundle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.core.net.toUri
import androidx.fragment.app.FragmentActivity
import app.raccoontail.backup.AutomaticBackups
import app.raccoontail.design.BookTheme
import app.raccoontail.design.theme.RaccoonTailTheme
import app.raccoontail.folders.FolderScans
import app.raccoontail.reader.discardRestoredPages
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

/**
 * Única actividad de la app: todas las pantallas son de Compose. Es una
 * FragmentActivity porque las páginas del lector de Readium son un fragment.
 */
@AndroidEntryPoint
class MainActivity : FragmentActivity() {
    @Inject lateinit var folderScans: FolderScans

    @Inject lateinit var automaticBackups: AutomaticBackups

    /** El libro que se pidió desde fuera y falta abrir. */
    private var openRequest by mutableStateOf<OpenRequest?>(null)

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
                // Los tonos de la app. Las pantallas de una obra ponen los suyos.
                BookTheme(palette = null) {
                    RaccoonTailApp(
                        openRequest = openRequest,
                        onRequestOpened = { openRequest = null }
                    )
                }
            }
        }
    }

    /** También al volver a la app: es cuando se acaba de copiar un libro. */
    override fun onStart() {
        super.onStart()
        folderScans.onAppOpened()
    }

    override fun onStop() {
        super.onStop()
        // Al girar el celular no se sale de la app.
        if (!isChangingConfigurations) automaticBackups.onAppLeft()
    }

    /** Llega aquí si la app ya estaba abierta. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        readRequest(intent)
    }

    private fun readRequest(intent: Intent) {
        // Al volver desde las apps recientes, Android repite la petición ya atendida.
        if (intent.flags and Intent.FLAG_ACTIVITY_LAUNCHED_FROM_HISTORY != 0) return

        val request = openRequest(intent.action, intent.dataString) ?: return
        if (request is OpenRequest.Book) contentResolver.keepReadPermission(request.uri.toUri())
        openRequest = request
    }
}
