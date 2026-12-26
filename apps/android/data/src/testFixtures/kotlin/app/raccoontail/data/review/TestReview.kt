package app.raccoontail.data.review

import android.content.Context
import app.raccoontail.data.book.BookDetails
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.folders.FolderFilesRepository
import app.raccoontail.data.folders.FoundFile
import app.raccoontail.data.folders.WatchedFolderRepository
import app.raccoontail.domain.ReviewEntry
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking

/** Una carpeta vigilada cuyos libros entran en la revisión con los datos que se digan. */
class TestReview(private val database: RaccoonTailDatabase, context: Context) {
    val files = FolderFilesRepository(database, Clock.System)
    val imports = ImportRepository(database, CoverFiles(context), Clock.System)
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

/** Los libros que se pueden aprobar, hayan pasado o no por los catálogos. */
suspend fun ReviewRepository.approvable(): List<Long> = entries
    .first()
    .filterIsInstance<ReviewEntry.SeriesGroup>()
    .flatMap { group -> group.approvable.map { it.fileId } }

fun volume(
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
