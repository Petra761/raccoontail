package app.raccoontail.ui.components

import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import app.raccoontail.design.BookTheme
import app.raccoontail.design.NoticeBand

/** Donde salen los avisos de los tomos y las series, con los tonos de la app. */
@Composable
fun NoticeHost(state: SnackbarHostState) = BookTheme(palette = null) {
    SnackbarHost(state) { NoticeBand(it) }
}
