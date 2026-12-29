package app.raccoontail.data.series

import androidx.room.withTransaction
import app.raccoontail.data.database.CoverSource
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.review.CoverFiles
import javax.inject.Inject
import kotlin.time.Clock

/** Quita series del estante. Los archivos se quedan en su carpeta y pasan a ignorados. */
class RemoveSeriesRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val covers: CoverFiles,
    private val clock: Clock
) {
    private val series = database.seriesDao()
    private val files = database.bookFileDao()

    /**
     * Borra la serie con sus tomos, su progreso y sus marcadores, también los de archivos que
     * ya no se encuentran. Todo o nada: si algo falla, no cambia nada. Devuelve `false` si la
     * serie ya no estaba.
     */
    suspend fun remove(seriesId: Long): Boolean {
        val volumes =
            database.withTransaction {
                val volumes = series.volumesOf(seriesId)
                val fileIds = files.ofSeries(seriesId)
                val now = clock.now()
                for (fileId in fileIds) {
                    files.updateIgnored(fileId, IgnoreReason.REMOVED_FROM_LIBRARY, now)
                    database.reviewDao().updateStatus(fileId, ReviewStatus.IGNORED, now)
                }
                database.readingProgressDao().delete(fileIds)
                database.bookmarkDao().deleteOfFiles(fileIds)
                volumes.takeIf { series.delete(seriesId) > 0 }
            } ?: return false

        // Al final: si la base de datos falla, las imágenes siguen haciendo falta.
        val chosen = volumes.filter {
            it.coverSource == CoverSource.USER
        }.mapNotNull { it.coverPath }
        covers.delete((volumes.flatMap { covers.userImages(it.id) } + chosen).distinct())
        return true
    }
}
