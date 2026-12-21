package app.raccoontail

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import app.raccoontail.ui.theme.RaccoonTailTheme

/** Única actividad de la app: todas las pantallas son de Compose. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        // Dibuja la app detrás de la barra de estado y la de navegación, y
        // ajusta solo el color de sus iconos según el tema claro u oscuro.
        enableEdgeToEdge()
        // Sin el velo semitransparente que Android pone en la barra de
        // navegación: la barra inferior de la app llega hasta el borde.
        window.isNavigationBarContrastEnforced = false
        setContent {
            RaccoonTailTheme {
                RaccoonTailApp()
            }
        }
    }
}
