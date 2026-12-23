package app.raccoontail.data.review

import app.raccoontail.data.book.BookDetails
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.folders.FolderFilesRepository
import app.raccoontail.data.folders.FoundFile
import app.raccoontail.data.folders.WatchedFolderRepository
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.runBlocking
import org.robolectric.RuntimeEnvironment

/** Una carpeta vigilada cuyos libros entran en la revisión con los datos que se digan. */
internal class TestReview(val database: RaccoonTailDatabase) {
    val files = FolderFilesRepository(database, Clock.System)
    val imports =
        ImportRepository(database, CoverFiles(RuntimeEnvironment.getApplication()), Clock.System)
    val folderId = runBlocking {
        WatchedFolderRepository(database, Clock.System).add("content://arbol", "Novelas")
    }

    /** Encuentra el archivo y lo importa. Devuelve su identificador. */
    suspend fun import(
        path: String,
        details: BookDetails = BookDetails(),
        fingerprint: String = path
    ): Long {
        find(path, fingerprint)
        val file = imports.filesToImport().single { it.uri == uri(path) }
        imports.saveProposal(file, details)
        return file.id
    }

    suspend fun find(path: String, fingerprint: String = path, modifiedAt: Long = 1) = files.save(
        folderId,
        FoundFile(
            uri = uri(path),
            name = path.substringAfterLast('/'),
            relativePath = path,
            sizeBytes = 100,
            modifiedAt = Instant.fromEpochSeconds(modifiedAt)
        ),
        fingerprint
    )

    fun uri(path: String) = "content://arbol/$path"
}

internal fun volume(
    series: String,
    number: Double?,
    title: String? = null,
    language: String? = "es",
    author: String? = null
) = BookDetails(
    title = title,
    series = series,
    volumeNumber = number,
    language = language,
    author = author
)
