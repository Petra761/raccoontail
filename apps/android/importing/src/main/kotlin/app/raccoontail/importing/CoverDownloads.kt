package app.raccoontail.importing

import app.raccoontail.catalog.CatalogException
import app.raccoontail.catalog.downloadCover
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.SavedWork
import io.ktor.client.HttpClient
import javax.inject.Inject

/** Baja las portadas de las obras que hacen falta. */
class CoverDownloads @Inject constructor(
    private val client: HttpClient,
    private val catalog: CatalogRepository
) {
    /** La misma obra con su portada. Si no se puede bajar, se queda sin ella. */
    suspend fun withCover(saved: SavedWork): SavedWork {
        val url = saved.work.coverUrl
        if (saved.coverPath != null || url == null) return saved
        return try {
            saved.copy(coverPath = catalog.saveCover(saved.id, client.downloadCover(url)))
        } catch (_: CatalogException) {
            saved
        }
    }
}
