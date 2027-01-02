package app.raccoontail.data.series

import android.graphics.Bitmap
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.domain.CoverSource
import javax.inject.Inject

/**
 * Un tomo recuperado de un respaldo, con la portada reducida o sin ella.
 *
 * @property files sus archivos que ya se encontraron: de uno de ellos sale la completa.
 */
data class IncompleteCover(val volumeId: Long, val files: List<BookOnDisk>)

data class BookOnDisk(val uri: String, val fingerprint: String)

/** Completa las portadas de un respaldo: unas vienen reducidas y otras no cabían. */
class IncompleteCoverRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val covers: CoverFiles,
    private val catalog: CatalogRepository
) {
    private val series = database.seriesDao()

    /** Los tomos cuya portada venía del archivo, si el archivo ya está. */
    suspend fun fromFiles(): List<IncompleteCover> = series
        .withIncompleteCover()
        .filter { it.coverSource == CoverSource.FILE }
        .map { volume ->
            val found =
                database.bookFileDao().ofVolume(volume.id).mapNotNull { file ->
                    file.fingerprint
                        ?.takeIf { file.presence == FilePresence.PRESENT }
                        ?.let { BookOnDisk(file.documentUri, it) }
                }
            IncompleteCover(volume.id, found)
        }.filter { it.files.isNotEmpty() }

    /** Las obras cuya portada lleva algún tomo. */
    suspend fun works(): List<SavedWork> = series
        .withIncompleteCover()
        .filter { it.coverSource == CoverSource.CATALOG }
        .map { it.seriesId }
        .distinct()
        .mapNotNull { series.catalogEntryId(it) }
        .distinct()
        .mapNotNull { catalog.byId(it) }

    /** Pone la portada completa, que venía en [file]. */
    suspend fun replace(volumeId: Long, file: BookOnDisk, cover: Bitmap) {
        val path = covers.save(cover, file.fingerprint)
        // Mientras se abría el libro, el usuario pudo elegir otra.
        series.completeCover(volumeId, path)
    }

    /** Pone la de una obra que ya estaba descargada. */
    suspend fun useCoverOf(work: SavedWork) {
        work.coverPath?.let { series.fillCovers(work.id, it) }
    }
}
