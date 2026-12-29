package app.raccoontail.reader

import androidx.core.net.toUri
import app.raccoontail.data.book.BookFinder
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.launch

/**
 * El libro que se está a punto de leer. Se empieza a abrir al tocar su portada, antes de entrar
 * en el lector, y así se espera menos.
 */
@Singleton
class UpcomingBook @Inject constructor(
    private val finder: BookFinder,
    private val opener: BookOpener
) {
    private class Preparation(val bookUri: String, val result: Deferred<OpenBookResult>)

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var preparation: Preparation? = null

    @Synchronized
    fun prepare(bookUri: String) {
        if (preparation?.bookUri == bookUri) return
        preparation?.let(::discard)
        preparation = Preparation(bookUri, scope.async { read(bookUri) })
    }

    /** Devuelve el libro ya abierto. Quien lo recibe se encarga de cerrarlo. */
    internal suspend fun open(bookUri: String): OpenBookResult =
        take(bookUri)?.result?.await() ?: read(bookUri)

    @Synchronized
    private fun take(bookUri: String): Preparation? =
        preparation?.takeIf { it.bookUri == bookUri }?.also { preparation = null }

    private suspend fun read(bookUri: String): OpenBookResult =
        opener.open(finder.find(bookUri).toUri())

    /** Nadie llegó a leerlo. */
    private fun discard(unused: Preparation) {
        scope.launch { (unused.result.await() as? OpenBookResult.Opened)?.publication?.close() }
    }
}
