package app.raccoontail.data.catalog

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import androidx.room.withTransaction
import app.raccoontail.data.database.CatalogEntryEntity
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.SeriesTitleEntity
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.MIN_SIMILARITY
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.titleKey
import app.raccoontail.domain.titleSimilarity
import javax.inject.Inject
import kotlin.time.Clock
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json

/** Open Library manda una imagen de un punto cuando no tiene la portada. */
private const val MIN_COVER_WIDTH = 40

/** Con este ancho se ve bien en la ficha de la serie. */
private const val COVER_WIDTH = 600

private val json = Json { ignoreUnknownKeys = true }

/**
 * Una obra de un catálogo, guardada en el celular.
 *
 * @property coverPath su portada, o `null` si no se ha descargado.
 */
data class SavedWork(val id: Long, val work: CatalogWork, val coverPath: String?)

/** Las obras que ya se consultaron: sirven sin conexión y evitan repetir consultas. */
class CatalogRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val covers: CoverFiles,
    private val clock: Clock
) {
    private val dao = database.catalogDao()

    /** Guarda [works] en el mismo orden. Si una ya estaba, la pone al día. */
    suspend fun save(works: List<CatalogWork>): List<SavedWork> = database.withTransaction {
        works.map { work ->
            val saved = dao.bySource(work.source, work.externalId)
            if (saved == null) {
                val entry = newEntry(work)
                SavedWork(dao.insert(entry), work, coverPath = null)
            } else {
                val merged = saved.toSavedWork()?.work?.let { work.withNamesOf(it) } ?: work
                dao.update(newEntry(merged).copy(id = saved.id, coverPath = saved.coverPath))
                SavedWork(saved.id, merged, saved.coverPath)
            }
        }
    }

    suspend fun byId(entryId: Long): SavedWork? = dao.byId(entryId)?.toSavedWork()

    /** Busca [text] entre lo ya consultado, de más a menos parecido. */
    suspend fun searchSaved(text: String, kind: SeriesKind): List<SavedWork> = dao
        .ofKind(kind)
        .mapNotNull { it.toSavedWork() }
        .map { saved -> saved to saved.work.titles.maxOf { titleSimilarity(text, it.text) } }
        .filter { (_, similarity) -> similarity >= MIN_SIMILARITY }
        .sortedByDescending { (_, similarity) -> similarity }
        .map { (saved, _) -> saved }

    /** Las obras entre las que hay que elegir para esos archivos en revisión. */
    suspend fun optionsForFiles(fileIds: List<Long>): List<SavedWork> =
        dao.optionsFor(fileIds).mapNotNull { it.toSavedWork() }

    /** Las obras entre las que hay que elegir para una serie del estante. */
    suspend fun optionsForSeries(seriesId: Long): List<SavedWork> =
        optionsForFiles(database.reviewDao().itemsOfSeries(seriesId).map { it.fileId })

    /**
     * Guarda la portada descargada y devuelve dónde quedó. Es `null` si no es una imagen o
     * está vacía.
     */
    suspend fun saveCover(entryId: Long, image: ByteArray): String? {
        val cover = withContext(Dispatchers.Default) { decode(image) }
        if (cover == null || cover.width < MIN_COVER_WIDTH) return null
        val path = covers.save(cover, "catalog_$entryId")
        database.withTransaction {
            dao.updateCover(entryId, path)
            // Quizá se aprobaron mientras se descargaba.
            database.seriesDao().fillCovers(entryId, path)
        }
        return path
    }

    /** Algunos catálogos mandan imágenes enormes: se abren ya reducidas. */
    private fun decode(image: ByteArray): Bitmap? {
        val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeByteArray(image, 0, image.size, options)
        options.inSampleSize = options.outWidth / COVER_WIDTH
        options.inJustDecodeBounds = false
        return BitmapFactory.decodeByteArray(image, 0, image.size, options)
    }

    private fun newEntry(work: CatalogWork) = CatalogEntryEntity(
        source = work.source,
        externalId = work.externalId,
        kind = work.kind,
        payloadJson = json.encodeToString(CatalogWork.serializer(), work),
        fetchedAt = clock.now()
    )

    /** Una búsqueda puede traer menos nombres que los que ya se tenían. */
    private fun CatalogWork.withNamesOf(saved: CatalogWork) = copy(
        titles = (titles + saved.titles).distinctBy { titleKey(it.text) },
        authors = authors.ifEmpty { saved.authors }
    )
}

/** Es `null` si lo guardado no se entiende: se vuelve a consultar. */
internal fun CatalogEntryEntity.toSavedWork(): SavedWork? =
    payloadJson.toWork()?.let { SavedWork(id, it, coverPath) }

internal fun String.toWork(): CatalogWork? = try {
    json.decodeFromString(CatalogWork.serializer(), this)
} catch (_: SerializationException) {
    null
}

/** Los nombres de la obra para la serie [seriesId], menos el que ya es su principal. */
internal fun CatalogWork.titleRows(seriesId: Long, mainTitle: String): List<SeriesTitleEntity> =
    titles
        .filter { titleKey(it.text) != titleKey(mainTitle) }
        .map { SeriesTitleEntity(seriesId = seriesId, title = it.text, titleType = it.type) }
