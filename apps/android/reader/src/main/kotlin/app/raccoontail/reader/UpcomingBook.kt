package app.raccoontail.reader

import androidx.core.net.toUri
import app.raccoontail.data.book.BookFinder
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
    private class Preparation(val bookUri: String, val result: Deferred<OpenBookResult>) {
        /** El archivo pudo arreglarse desde entonces: hay que probar otra vez. */
        @OptIn(ExperimentalCoroutinesApi::class)
        fun hasFailed() = result.isCompleted &&
            (result.isCancelled || result.getCompleted() is OpenBookResult.Failed)
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var preparation: Preparation? = null

    @Synchronized
    fun prepare(bookUri: String) {
        val current = preparation
        if (current?.bookUri == bookUri && !current.hasFailed()) return
        forget()
        preparation = Preparation(bookUri, scope.async { read(bookUri) })
    }

    /** Al final no se va a leer. Si se pide otra vez, se vuelve a abrir el archivo. */
    @Synchronized
    fun forget() {
        preparation?.let(::discard)
        preparation = null
    }

    /** Devuelve el libro ya abierto. Quien lo recibe se encarga de cerrarlo. */
    internal suspend fun open(bookUri: String): OpenBookResult {
        val prepared = take(bookUri) ?: return read(bookUri)
        return try {
            prepared.result.await()
        } catch (e: CancellationException) {
            // El lector se cerró mientras esperaba.
            discard(prepared)
            throw e
        }
    }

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
