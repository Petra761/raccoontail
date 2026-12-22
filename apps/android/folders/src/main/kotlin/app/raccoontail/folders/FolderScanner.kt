package app.raccoontail.folders

import app.raccoontail.data.book.FileFingerprinter
import app.raccoontail.data.folders.FolderFilesRepository
import app.raccoontail.data.folders.FoundFile
import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.data.folders.WatchedFolderRepository
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Por dónde va la revisión de las carpetas. */
sealed interface ScanProgress {
    /** No hay ninguna revisión en marcha. */
    data object Idle : ScanProgress

    /** Busca qué archivos hay; todavía no se sabe cuántos son. */
    data class Listing(val folderName: String) : ScanProgress

    data class Checking(val folderName: String, val done: Int, val total: Int) : ScanProgress
}

/**
 * Revisa las carpetas vigiladas y pone al día la colección. Es uno solo para toda la app:
 * así nunca hay dos revisiones a la vez y las pantallas ven el avance.
 */
@Singleton
class FolderScanner @Inject internal constructor(
    private val folders: WatchedFolderRepository,
    private val files: FolderFilesRepository,
    private val reader: FolderReader,
    private val fingerprinter: FileFingerprinter
) {
    private val turn = Mutex()

    private val _progress = MutableStateFlow<ScanProgress>(ScanProgress.Idle)
    val progress: StateFlow<ScanProgress> = _progress.asStateFlow()

    /** Revisa todas las carpetas y devuelve cuántos libros nuevos encontró. */
    suspend fun scan(): Int = turn.withLock {
        try {
            fingerprintLooseFiles()
            // Primero se mira qué falta en todas las carpetas: un libro que pasó de una a
            // otra tiene que constar como no encontrado antes de reconocerlo en la nueva.
            val filesByFolder = folders.all().associateWith { listFiles(it) }
            val newBooks = filesByFolder.entries.sumOf { (folder, found) ->
                if (found == null) 0 else checkFiles(folder, found)
            }
            files.joinTwins()
            newBooks
        } finally {
            _progress.value = ScanProgress.Idle
        }
    }

    private suspend fun fingerprintLooseFiles() {
        for (uri in files.looseWithoutFingerprint()) {
            fingerprinter.fingerprint(uri)?.let { files.saveFingerprint(uri, it) }
        }
    }

    /** Los EPUB de [folder], o `null` si no hay acceso. Marca los que ya no están. */
    private suspend fun listFiles(folder: WatchedFolder): List<FoundFile>? {
        _progress.value = ScanProgress.Listing(folder.name)
        return when (val listing = reader.list(folder.treeUri)) {
            is FolderListing.NoAccess -> {
                folders.markWithoutAccess(folder.id)
                null
            }

            is FolderListing.Listed -> {
                // Si no se pudo leer todo, un archivo que no aparece quizá sigue ahí.
                if (listing.complete) {
                    files.markMissing(folder.id, listing.files.map { it.uri }.toSet())
                }
                listing.files
            }
        }
    }

    private suspend fun checkFiles(folder: WatchedFolder, found: List<FoundFile>): Int {
        var newBooks = 0
        found.forEachIndexed { index, file ->
            _progress.value = ScanProgress.Checking(folder.name, done = index, found.size)
            if (isNewBook(folder.id, file)) newBooks++
        }
        folders.markScanned(folder.id)
        return newBooks
    }

    private suspend fun isNewBook(folderId: Long, file: FoundFile): Boolean {
        if (files.confirmUnchanged(folderId, file)) return false
        // Ilegible o a medio copiar: la próxima revisión lo intenta otra vez.
        val fingerprint = fingerprinter.fingerprint(file.uri, file.sizeBytes) ?: return false
        return files.save(folderId, file, fingerprint)
    }
}
