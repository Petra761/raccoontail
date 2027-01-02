package app.raccoontail.data.catalog

import androidx.room.withTransaction
import app.raccoontail.data.database.ProposalSource
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReviewItemEntity
import app.raccoontail.data.database.ReviewStatus
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.SeriesTitleEntity
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.data.review.fileTitles
import app.raccoontail.data.series.toShelfSeries
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.advancedTo
import app.raccoontail.domain.findWork
import app.raccoontail.domain.findWorkOrTitle
import app.raccoontail.domain.titleKey
import javax.inject.Inject
import kotlin.time.Clock

/** Qué portada se queda un libro al identificarlo. */
enum class CoverChoice { FILE, CATALOG }

/** Cómo estaba todo antes de identificar una serie o un tomo, para poder deshacerlo. */
class Identification internal constructor(
    /** La serie que queda: si se unieron dos, la que ya tenía esa obra. */
    val seriesId: Long,
    /** La serie que ya no está porque sus tomos pasaron a [seriesId]. */
    val goneSeriesId: Long?,
    internal val before: List<SeriesCopy>,
    internal val itemsBefore: List<ReviewItemEntity>,
    internal val newTitleIds: List<Long>,
    /** Cómo quedó [seriesId], para saber al deshacer si se marcó o desmarcó como favorita. */
    internal val favoriteAfter: Boolean,
    /** Cómo quedaron los tomos, para saber al deshacer cuáles se leyeron mientras tanto. */
    internal val volumesAfter: List<VolumeEntity>,
    /** La serie que se creó para un tomo que estaba en otra. */
    internal val createdSeriesId: Long? = null
)

/** Una serie con todo lo que cuelga de ella. */
internal class SeriesCopy(
    val series: SeriesEntity,
    val titles: List<SeriesTitleEntity>,
    val authors: List<String>,
    val volumes: List<VolumeEntity>,
    /** En qué tomo está cada archivo. */
    val volumeByFile: Map<Long, Long>
)

/** Dice qué obra del catálogo es un libro en revisión o una serie del estante. */
class IdentifyRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val covers: CoverFiles,
    private val clock: Clock
) {
    private val files = database.bookFileDao()
    private val review = database.reviewDao()
    private val series = database.seriesDao()
    private val catalog = database.catalogDao()

    /** La portada que trae el archivo, o `null` si no trae. */
    suspend fun fileCover(fileId: Long): String? =
        files.byId(fileId)?.let { covers.of(it.fingerprint ?: "$fileId") }

    /**
     * Los archivos en revisión son de la obra [entryId], que se llamará [title].
     *
     * @param volumes el tomo de cada archivo.
     * @param cover solo cuenta con un archivo: con varios, cada uno conserva la suya.
     */
    suspend fun identifyFiles(
        entryId: Long,
        title: String,
        volumes: Map<Long, Double?>,
        cover: CoverChoice
    ) = database.withTransaction {
        val saved = catalog.byId(entryId)?.toSavedWork() ?: return@withTransaction
        val pending = review.pending().map { it.book.fileId }.toSet()
        for ((fileId, volumeNumber) in volumes) {
            val item = review.byFile(fileId)?.takeIf { fileId in pending } ?: continue
            val useCatalogCover = cover == CoverChoice.CATALOG && volumes.size == 1
            review.update(
                item.copy(
                    status = ReviewStatus.READY,
                    proposalSource = ProposalSource.CATALOG,
                    proposedKind = saved.work.kind,
                    proposedTitle = title,
                    proposedVolumeNumber = volumeNumber,
                    proposedAuthor = saved.work.authors.firstOrNull() ?: item.proposedAuthor,
                    proposedCoverPath =
                        saved.coverPath.takeIf { useCatalogCover } ?: fileCover(fileId),
                    chosenCatalogEntryId = entryId,
                    needsCheck = false,
                    updatedAt = clock.now()
                )
            )
        }
    }

    /**
     * La serie es la obra [entryId] y se llamará [title]. Conserva sus tomos y su progreso. Si
     * esa obra ya estaba en el estante, las dos series se unen. Devuelve cómo estaba todo, o
     * `null` si la serie ya no existe.
     */
    suspend fun identifySeries(seriesId: Long, entryId: Long, title: String): Identification? =
        database.withTransaction {
            val changed = copyOf(seriesId) ?: return@withTransaction null
            val saved = catalog.byId(entryId)?.toSavedWork() ?: return@withTransaction null
            val sameWork = shelfWithout(seriesId).findWork(entryId, saved.work)
            identify(changed, saved, title, sameWork, pendingItemsOf(changed.series))
        }

    /**
     * Solo ese tomo es de la obra [entryId], con el número [number]. Pasa a la serie de esa obra
     * o, si no está en el estante, estrena una que se llamará [title]. Los demás tomos de su
     * serie no cambian. Devuelve cómo estaba todo, o `null` si el tomo ya no existe.
     */
    suspend fun identifyVolume(
        volumeId: Long,
        entryId: Long,
        title: String,
        number: Double?
    ): Identification? = database.withTransaction {
        val volume = series.volume(volumeId) ?: return@withTransaction null
        val original = copyOf(volume.seriesId) ?: return@withTransaction null
        val saved = catalog.byId(entryId)?.toSavedWork() ?: return@withTransaction null

        // Primero se queda solo en una serie. Lo demás es identificar esa serie.
        val isAlone = original.volumes.size == 1
        val ownSeriesId = if (isAlone) original.series.id else createSeries(title, saved.work)
        series.update(volume.copy(seriesId = ownSeriesId, number = number))

        val sameWork = shelfWithout(ownSeriesId).findWorkOrTitle(entryId, saved.work, title)
        val own = checkNotNull(copyOf(ownSeriesId))
        val done = identify(own, saved, title, sameWork, pending = emptyList())

        // Al deshacer cuenta la serie de la que salió, no la que se creó por el camino.
        val alreadyCopied = setOf(ownSeriesId, original.series.id)
        Identification(
            seriesId = done.seriesId,
            goneSeriesId = done.goneSeriesId.takeIf { isAlone },
            before = listOf(original) + done.before.filter { it.series.id !in alreadyCopied },
            itemsBefore = done.itemsBefore,
            newTitleIds = done.newTitleIds,
            favoriteAfter = done.favoriteAfter,
            volumesAfter = done.volumesAfter + series.volumesOf(original.series.id),
            createdSeriesId = ownSeriesId.takeIf { !isAlone }
        )
    }

    /**
     * [changed] es la obra [saved]. Si está en el estante como [sameWork], se unen. [pending] son
     * los libros por aprobar que van con ella.
     */
    private suspend fun identify(
        changed: SeriesCopy,
        saved: SavedWork,
        title: String,
        sameWork: ShelfSeries?,
        pending: List<ReviewItemEntity>
    ): Identification {
        val into = sameWork?.let { copyOf(it.id) }
        val target = into ?: changed
        val before = listOfNotNull(changed, into)
        val items = before.flatMap { review.itemsOfSeries(it.series.id) } + pending

        if (into != null) merge(changed, into)
        val isFavorite = before.any { it.series.isFavorite }
        series.update(
            target.series.copy(
                kind = saved.work.kind,
                primaryTitle = title,
                catalogEntryId = saved.id,
                isFavorite = isFavorite
            )
        )
        val newTitleIds = replaceTitles(target.series.id, before, saved, title)
        if (saved.work.authors.isNotEmpty()) {
            replaceAuthors(target.series.id, saved.work.authors)
        }
        replaceCatalogCovers(target.series.id, saved.coverPath)
        items.forEach { review.update(it.identifiedAs(saved.id)) }

        return Identification(
            seriesId = target.series.id,
            goneSeriesId = if (into == null) null else changed.series.id,
            before = before,
            itemsBefore = items,
            newTitleIds = newTitleIds,
            favoriteAfter = isFavorite,
            volumesAfter = series.volumesOf(target.series.id)
        )
    }

    private suspend fun createSeries(title: String, work: CatalogWork): Long = series.insert(
        SeriesEntity(kind = work.kind, primaryTitle = title, createdAt = clock.now())
    )

    private suspend fun shelfWithout(seriesId: Long): List<ShelfSeries> =
        series.shelf().filter { it.series.id != seriesId }.map { it.toShelfSeries() }

    /**
     * Deja las series como estaban. Lo que entró después en ellas se queda, igual que lo que se
     * leyó o se marcó y la portada que se eligió: el aviso con "Deshacer" puede seguir ahí tras
     * un rato leyendo.
     */
    suspend fun undo(identification: Identification) = database.withTransaction {
        val volumesNow = identification.volumesAfter.mapNotNull { series.volume(it.id) }
        val favoriteNow = series.isFavorite(identification.seriesId)

        // Primero lo nuevo: un nombre no puede estar dos veces.
        series.deleteTitles(identification.newTitleIds)
        for (copy in identification.before) {
            series.upsert(copy.series)
            series.upsertTitles(copy.titles)
            series.upsertVolumes(copy.volumes)
            replaceAuthors(copy.series.id, copy.authors)
            for ((fileId, volumeId) in copy.volumeByFile) files.updateVolume(fileId, volumeId)
        }
        identification.itemsBefore.forEach { review.update(it) }
        keepChanges(identification, volumesNow)
        if (favoriteNow != null && favoriteNow != identification.favoriteAfter) {
            series.updateFavorite(identification.seriesId, favoriteNow)
        }
        // La que se creó para un tomo sobra, salvo que haya entrado otro.
        series.deleteEmptySeries(listOfNotNull(identification.createdSeriesId))
    }

    /** Devuelve a los tomos ya restaurados lo que cambió en [volumesNow] desde la identificación. */
    private suspend fun keepChanges(
        identification: Identification,
        volumesNow: List<VolumeEntity>
    ) {
        val volumesAfter = identification.volumesAfter.associateBy { it.id }
        for (now in volumesNow) {
            val after = volumesAfter.getValue(now.id)
            val statusChanged =
                now.readingStatus != after.readingStatus ||
                    now.statusSetManually != after.statusSetManually
            val lastRead = now.lastReadFileId
            // Si se habían juntado dos tomos, lo leído es del que recupera ese archivo.
            val volumeId = lastRead?.let { files.byId(it)?.volumeId } ?: now.id
            if (statusChanged) {
                series.updateStatus(
                    volumeId,
                    now.readingStatus,
                    now.statusSetManually,
                    now.statusChangedAt
                )
            }
            if (lastRead != null && lastRead != after.lastReadFileId) {
                series.updateLastReadFile(volumeId, lastRead)
            }
            // La del catálogo no se conserva: es de la obra que se está deshaciendo.
            if (now.coverPath != after.coverPath && now.coverSource != CoverSource.CATALOG) {
                series.updateCover(now.id, now.coverPath, now.coverSource)
            }
        }
    }

    /** No vuelve a sugerir nada para esa serie. */
    suspend fun dismissSuggestion(seriesId: Long) =
        changeSuggestion(seriesId, ReviewStatus.SUGGESTION, ReviewStatus.DISMISSED)

    suspend fun restoreSuggestion(seriesId: Long) =
        changeSuggestion(seriesId, ReviewStatus.DISMISSED, ReviewStatus.SUGGESTION)

    private suspend fun changeSuggestion(seriesId: Long, from: ReviewStatus, to: ReviewStatus) =
        database.withTransaction {
            review
                .itemsOfSeries(seriesId)
                .filter { it.status == from }
                .forEach { review.updateStatus(it.fileId, to, clock.now()) }
        }

    private suspend fun copyOf(seriesId: Long): SeriesCopy? {
        val row = series.shelf().find { it.series.id == seriesId } ?: return null
        return SeriesCopy(
            series = row.series,
            titles = row.otherTitles,
            authors = series.authors(seriesId),
            volumes = row.volumes.map { it.volume },
            volumeByFile =
                row.volumes
                    .flatMap { volume -> volume.files.map { it.file.id to volume.volume.id } }
                    .toMap()
        )
    }

    /**
     * Los tomos por aprobar que se proponían para la obra que tenía la serie. Van con ella: el
     * error era el mismo.
     */
    private suspend fun pendingItemsOf(old: SeriesEntity): List<ReviewItemEntity> {
        val oldEntryId = old.catalogEntryId ?: return emptyList()
        return review
            .pending()
            .filter { it.book.catalogEntryId == oldEntryId }
            .mapNotNull { review.byFile(it.book.fileId) }
    }

    /** Pasa los tomos de [from] a [into]. Si las dos tienen un tomo, sus archivos se juntan. */
    private suspend fun merge(from: SeriesCopy, into: SeriesCopy) {
        for (volume in from.volumes) {
            val same = into.volumes.find { it.number == volume.number }
            if (same == null) {
                series.update(volume.copy(seriesId = into.series.id))
                continue
            }
            from.volumeByFile
                .filterValues { it == volume.id }
                .keys
                .forEach { files.updateVolume(it, same.id) }
            val status = same.readingStatus.advancedTo(volume.readingStatus)
            val withStatus = if (status == same.readingStatus) same else volume
            // La imagen que eligió el usuario manda sobre la que puso la app.
            val isChosen =
                volume.coverSource == CoverSource.USER && same.coverSource != CoverSource.USER
            val cover = if (same.coverPath == null || isChosen) volume else same
            series.update(
                same.copy(
                    coverPath = cover.coverPath,
                    coverSource = cover.coverSource,
                    spineColor = cover.spineColor,
                    readingStatus = status,
                    statusSetManually = withStatus.statusSetManually,
                    statusChangedAt = withStatus.statusChangedAt,
                    lastReadFileId = latestRead(same.lastReadFileId, volume.lastReadFileId)
                )
            )
        }
        series.delete(from.series.id)
    }

    private suspend fun latestRead(one: Long?, other: Long?): Long? {
        val progress = database.readingProgressDao()
        return listOfNotNull(one, other).maxByOrNull {
            progress.byFile(it)?.updatedAt?.toEpochMilliseconds() ?: 0
        }
    }

    /**
     * Deja los nombres de la obra, los que traen los archivos y los que escribió el usuario.
     * Los de la obra que tenía antes se van. Devuelve los identificadores de los nuevos.
     */
    private suspend fun replaceTitles(
        seriesId: Long,
        before: List<SeriesCopy>,
        saved: SavedWork,
        mainTitle: String
    ): List<Long> {
        val kept =
            before.flatMap { copy ->
                val oldWork =
                    copy.series.catalogEntryId?.let { catalog.byId(it) }?.toSavedWork()?.work
                val oldKeys = oldWork?.titles.orEmpty().map { titleKey(it.text) }
                val main =
                    copy.series.primaryTitle
                        .takeIf { titleKey(it) !in oldKeys }
                        ?.let { it to TitleType.OTHER }
                val others =
                    copy.titles
                        .filterNot { it.titleType.isFromCatalog }
                        .map { it.title to it.titleType }
                val inFiles =
                    copy.volumeByFile.keys
                        .mapNotNull { files.byId(it) }
                        .flatMap { it.fileTitles() }
                        .map { it.title to it.type }
                listOfNotNull(main) + others + inFiles
            }
        series.deleteTitles(before.flatMap { copy -> copy.titles.map { it.id } })
        return series.insertTitles(
            (saved.work.titles.map { it.text to it.type } + kept)
                .filter { (text, _) -> titleKey(text) != titleKey(mainTitle) }
                .distinctBy { (text, _) -> titleKey(text) }
                .map { (text, type) ->
                    SeriesTitleEntity(seriesId = seriesId, title = text, titleType = type)
                }
        )
    }

    private suspend fun replaceAuthors(seriesId: Long, authors: List<String>) {
        series.unlinkAuthors(seriesId)
        for (author in authors) {
            series.insertAuthor(author)
            series.linkAuthor(seriesId, author)
        }
    }

    /** Las portadas de los archivos se quedan; las que venían de otra obra, no. */
    private suspend fun replaceCatalogCovers(seriesId: Long, coverPath: String?) {
        val volumes = series.shelf().first { it.series.id == seriesId }.volumes.map { it.volume }
        volumes
            .filter { it.coverSource == null || it.coverSource == CoverSource.CATALOG }
            .forEach {
                series.update(
                    it.copy(
                        coverPath = coverPath,
                        coverSource = coverPath?.let { CoverSource.CATALOG },
                        spineColor = it.spineColor.takeIf { _ -> it.coverPath == coverPath }
                    )
                )
            }
    }

    private fun ReviewItemEntity.identifiedAs(entryId: Long) = copy(
        status =
            when (status) {
                ReviewStatus.SUGGESTION, ReviewStatus.DISMISSED -> ReviewStatus.APPROVED
                else -> status
            },
        approvedOffline = false,
        chosenCatalogEntryId = entryId,
        updatedAt = clock.now()
    )
}
