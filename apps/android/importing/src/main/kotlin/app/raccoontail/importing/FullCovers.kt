package app.raccoontail.importing

import app.raccoontail.data.book.BookDetailsReader
import app.raccoontail.data.book.BookDetailsResult
import app.raccoontail.data.series.IncompleteCover
import app.raccoontail.data.series.IncompleteCoverRepository
import javax.inject.Inject
import kotlinx.coroutines.CancellationException

/**
 * Consigue las portadas completas de los tomos recuperados de un respaldo: del archivo, en
 * cuanto aparece, o del catálogo.
 */
class FullCovers @Inject constructor(
    private val incomplete: IncompleteCoverRepository,
    private val reader: BookDetailsReader,
    private val downloads: CoverDownloads
) {
    suspend fun load() {
        incomplete.fromFiles().forEach { loadFromFile(it) }
        for (work in incomplete.works()) {
            if (work.coverPath == null) downloads.withCover(work) else incomplete.useCoverOf(work)
        }
    }

    private suspend fun loadFromFile(volume: IncompleteCover) {
        for (file in volume.files) {
            val result =
                try {
                    reader.read(file.uri)
                } catch (exception: CancellationException) {
                    throw exception
                } catch (_: RuntimeException) {
                    // Un libro tan roto que hace fallar a Readium no puede detener a los demás.
                    continue
                }
            val cover = (result as? BookDetailsResult.Read)?.details?.cover ?: continue
            incomplete.replace(volume.volumeId, file, cover)
            return
        }
    }
}
