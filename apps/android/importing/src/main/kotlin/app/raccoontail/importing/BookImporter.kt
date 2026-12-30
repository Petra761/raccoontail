package app.raccoontail.importing

import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookDetailsResult
import app.raccoontail.data.review.FileToImport
import app.raccoontail.data.review.ImportRepository
import app.raccoontail.domain.UnreadableReason
import app.raccoontail.folders.AfterScan
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Cuántos libros nuevos se han leído ya. */
data class ImportProgress(val done: Int, val total: Int)

/**
 * Abre cada libro nuevo, deduce qué es y lo deja en la lista de revisión. Al final pide que
 * se consulten los catálogos y completa las portadas de los tomos recuperados. Corre al terminar
 * cada búsqueda de libros. Es uno solo para toda la app: así las pantallas ven el avance.
 */
@Singleton
class BookImporter @Inject constructor(
    private val books: ImportRepository,
    private val reader: BookDetailsReader,
    private val fullCovers: FullCovers,
    private val lookups: LookupScheduler
) : AfterScan {
    private val _progress = MutableStateFlow<ImportProgress?>(null)

    /** Es `null` si no se está importando nada. */
    val progress: StateFlow<ImportProgress?> = _progress.asStateFlow()

    override suspend fun run() {
        val files = books.filesToImport()
        try {
            files.forEachIndexed { index, file ->
                _progress.value = ImportProgress(done = index, total = files.size)
                import(file)
            }
        } finally {
            _progress.value = null
        }
        fullCovers.load()
        // También si no hay libros nuevos: pudo quedar algo de otra vez.
        lookups.lookUpSoon()
    }

    /** Guarda cada libro por separado: si se interrumpe, la próxima vez sigue con el resto. */
    private suspend fun import(file: FileToImport) {
        when (val result = read(file)) {
            is BookDetailsResult.Read -> books.saveProposal(file, result.details)

            is BookDetailsResult.Unreadable -> books.saveUnreadable(file, result.reason)

            // Sigue pendiente: la próxima búsqueda lo intenta otra vez.
            is BookDetailsResult.TryLater -> Unit
        }
    }

    private suspend fun read(file: FileToImport): BookDetailsResult = try {
        reader.read(file.uri)
    } catch (exception: CancellationException) {
        throw exception
    } catch (_: RuntimeException) {
        // Un libro tan roto que hace fallar a Readium no puede detener a los demás.
        BookDetailsResult.Unreadable(UnreadableReason.DAMAGED)
    }
}
