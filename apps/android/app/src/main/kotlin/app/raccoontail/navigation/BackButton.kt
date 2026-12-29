package app.raccoontail.navigation

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalView
import androidx.core.view.ViewCompat
import androidx.core.view.WindowInsetsCompat

/**
 * El celular tiene un botón para volver, y no el gesto desde el borde. El gesto mueve una hoja con
 * el dedo; con el botón, el libro y la ficha se cierran como con su flecha.
 */
@Composable
fun hasBackButton(): Boolean {
    val view = LocalView.current
    return remember(view) {
        val edges =
            ViewCompat
                .getRootWindowInsets(view)
                ?.getInsetsIgnoringVisibility(WindowInsetsCompat.Type.systemGestures())
        edges != null && edges.left == 0 && edges.right == 0
    }
}
