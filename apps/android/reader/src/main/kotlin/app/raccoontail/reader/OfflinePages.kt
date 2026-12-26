package app.raccoontail.reader

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.webkit.ProxyConfig
import androidx.webkit.ProxyController
import androidx.webkit.WebViewFeature
import kotlin.coroutines.resume
import kotlinx.coroutines.suspendCancellableCoroutine

/** Una dirección del propio celular donde nadie puede escuchar: el puerto 1 es del sistema. */
private const val NOWHERE = "127.0.0.1:1"

/**
 * Deja sin internet a las páginas de los libros y devuelve `true` cuando ya lo están.
 *
 * Un EPUB puede traer código, y con internet podría avisar a alguien de qué se lee y cuándo. La
 * app tiene ese permiso solo para los catálogos.
 */
@Composable
internal fun rememberPagesAreOffline(): Boolean {
    val areOffline by produceState(initialValue = false) {
        disconnectPages()
        value = true
    }
    return areOffline
}

/**
 * Manda todas las conexiones de los WebView de la app a [NOWHERE]. Las páginas del libro no
 * pasan por ahí: Readium las entrega sin usar la red.
 */
private suspend fun disconnectPages() {
    // Lo tienen todas las versiones de WebView desde Android 10.
    if (!WebViewFeature.isFeatureSupported(WebViewFeature.PROXY_OVERRIDE)) return
    val config =
        ProxyConfig.Builder()
            .addProxyRule(NOWHERE)
            // Sin esto, las direcciones del propio celular se saltarían la regla.
            .removeImplicitRules()
            .build()
    suspendCancellableCoroutine { continuation ->
        ProxyController.getInstance().setProxyOverride(
            config,
            Runnable::run
        ) { continuation.resume(Unit) }
    }
}
