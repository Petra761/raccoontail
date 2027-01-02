package app.raccoontail.data.backup

import androidx.room.withTransaction
import app.raccoontail.data.catalog.CatalogRepository
import app.raccoontail.data.catalog.toWork
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.FilePresence
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReadingProgressEntity
import app.raccoontail.data.database.SeriesEntity
import app.raccoontail.data.database.SeriesTitleEntity
import app.raccoontail.data.database.ShelfSeriesRow
import app.raccoontail.data.database.VolumeEntity
import app.raccoontail.data.review.CoverFiles
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.backup.Library
import app.raccoontail.domain.backup.LibraryBookmark
import app.raccoontail.domain.backup.LibraryCover
import app.raccoontail.domain.backup.LibraryFile
import app.raccoontail.domain.backup.LibraryIgnored
import app.raccoontail.domain.backup.LibraryProgress
import app.raccoontail.domain.backup.LibrarySeries
import app.raccoontail.domain.backup.LibraryTitle
import app.raccoontail.domain.backup.LibraryVolume
import java.io.File
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * Pasa la colección de la base de datos a la forma del respaldo, y al revés. Quien lee, cambia y
 * guarda tiene que hacerlo todo en una transacción: mientras tanto pueden escribir la revisión
 * de carpetas, el lector o la voz.
 */
class LibraryStore @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val catalog: CatalogRepository,
    private val covers: CoverFiles,
    private val clock: Clock
) {
    private val series = database.seriesDao()
    private val files = database.bookFileDao()
    private val progress = database.readingProgressDao()
    private val bookmarks = database.bookmarkDao()

    /**
     * Toda la colección, también lo que espera en la revisión. Faltan los archivos sin huella:
     * no habría forma de reconocerlos en otro celular.
     */
    suspend fun read(): Library = database.withTransaction {
        val progressByFile = progress.all().associateBy { it.fileId }
        val bookmarksByFile = bookmarks.all().groupBy { it.fileId }
        // De las copias exactas queda la que más conviene conservar.
        val rows = files.allWithFingerprint().distinctBy { it.fingerprint }
        val fileById =
            rows.associate { row ->
                row.id to
                    row.toLibraryFile(progressByFile[row.id], bookmarksByFile[row.id].orEmpty())
            }
        val byVolume = rows.filter { it.volumeId != null }.groupBy { it.volumeId }
        Library(
            series =
                series.shelf().map { row ->
                    row.toLibrarySeries { volumeId ->
                        byVolume[volumeId].orEmpty().map { fileById.getValue(it.id) }
                    }
                },
            looseFiles = rows.filter { it.volumeId == null }.map { fileById.getValue(it.id) }
        )
    }

    private suspend fun ShelfSeriesRow.toLibrarySeries(filesOf: (Long) -> List<LibraryFile>) =
        LibrarySeries(
            kind = series.kind,
            title = series.primaryTitle,
            otherTitles = otherTitles.map { LibraryTitle(it.title, it.titleType, it.language) },
            authors = authors,
            isFavorite = series.isFavorite,
            addedAt = series.createdAt,
            work =
                series.catalogEntryId
                    ?.let { database.catalogDao().byId(it) }
                    ?.payloadJson
                    ?.toWork(),
            volumes = volumes.map { it.volume.toLibraryVolume(filesOf(it.volume.id)) },
            localId = series.id
        )

    private fun VolumeEntity.toLibraryVolume(volumeFiles: List<LibraryFile>) = LibraryVolume(
        number = number,
        title = title,
        addedAt = createdAt,
        status = readingStatus,
        isStatusManual = statusSetManually,
        statusChangedAt = statusChangedAt,
        lastReadFile = volumeFiles.find { it.localId == lastReadFileId }?.fingerprint,
        cover = libraryCover(),
        files = volumeFiles,
        localId = id
    )

    private fun VolumeEntity.libraryCover(): LibraryCover? {
        val path = coverPath
        // Sin imagen pero con origen: es la de un respaldo en el que no cabía, y aún se espera.
        if (path == null && coverSource == null) return null
        val source = coverSource ?: CoverSource.FILE
        return LibraryCover(
            image = "$id.jpg",
            source = source,
            chosenAt = path?.takeIf { source == CoverSource.USER }?.let(covers::chosenAt),
            path = path
        )
    }

    /**
     * Guarda [merged], que salió de sumar algo a [local]. Solo escribe lo que cambió, y nunca
     * borra. Los archivos nuevos constan como no encontrados hasta que aparezcan.
     */
    suspend fun save(merged: Library, local: Library) = database.withTransaction {
        val before = LocalRows(local)
        merged.series.forEach { saveSeries(it, before) }
        merged.looseFiles.forEach { saveFile(it, before, volumeId = null) }
    }

    /** Lo que ya había, por su fila en la base de datos. */
    private class LocalRows(library: Library) {
        val series = library.series.associateBy { it.localId }
        val volumes = library.volumes.associateBy { it.localId }
        val looseFiles = library.looseFiles.associateBy { it.localId }
        val files = looseFiles + library.volumes.flatMap { it.files }.associateBy { it.localId }
    }

    private suspend fun saveSeries(one: LibrarySeries, before: LocalRows) {
        val known = one.localId?.let { before.series[it] }
        if (one == known) return
        val id = known?.localId ?: insertSeries(one)
        if (known != null) {
            if (one.isFavorite != known.isFavorite) series.updateFavorite(id, one.isFavorite)
            if (one.work != known.work) series.updateCatalogEntry(id, entryOf(one))
        }
        val newTitles = one.otherTitles - known?.otherTitles.orEmpty().toSet()
        series.insertTitles(
            newTitles.map {
                SeriesTitleEntity(
                    seriesId = id,
                    title = it.text,
                    titleType = it.type,
                    language = it.language
                )
            }
        )
        for (author in one.authors - known?.authors.orEmpty().toSet()) {
            series.insertAuthor(author)
            series.linkAuthor(id, author)
        }
        one.volumes.forEach { saveVolume(it, id, before) }
    }

    private suspend fun insertSeries(one: LibrarySeries) = series.insert(
        SeriesEntity(
            kind = one.kind,
            primaryTitle = one.title,
            catalogEntryId = entryOf(one),
            isFavorite = one.isFavorite,
            createdAt = one.addedAt
        )
    )

    /** La obra de la serie, guardada en el celular. */
    private suspend fun entryOf(one: LibrarySeries): Long? =
        one.work?.let { catalog.save(listOf(it)).single().id }

    private suspend fun saveVolume(one: LibraryVolume, seriesId: Long, before: LocalRows) {
        val known = one.localId?.let { before.volumes[it] }
        if (one == known) return
        val id =
            known?.localId
                ?: series.insert(
                    VolumeEntity(
                        seriesId = seriesId,
                        number = one.number,
                        createdAt = one.addedAt
                    )
                )
        val fileIds = one.files.associate { it.fingerprint to saveFile(it, before, id) }

        val row = checkNotNull(series.volume(id))
        val withDetails =
            row.copy(
                title = one.title,
                readingStatus = one.status,
                statusSetManually = one.isStatusManual,
                statusChangedAt = one.statusChangedAt,
                lastReadFileId = one.lastReadFile?.let(fileIds::get) ?: row.lastReadFileId
            )
        val cover = one.cover
        val image = cover?.path
        series.update(
            if (cover == null || cover == known?.cover) {
                withDetails
            } else {
                withDetails.copy(
                    coverPath = image?.let { covers.saveFromBackup(File(it), id, cover.chosenAt) },
                    coverSource = cover.source,
                    spineColor = null
                )
            }
        )
    }

    /** Devuelve su fila. */
    private suspend fun saveFile(one: LibraryFile, before: LocalRows, volumeId: Long?): Long {
        val known = one.localId?.let { before.files[it] }
        val id = known?.localId ?: files.insert(one.toMissingRow(volumeId))
        if (one == known) return id
        if (known != null) {
            val row = checkNotNull(files.byId(id))
            files.update(
                row.copy(
                    language = one.language,
                    embeddedTitle = one.title,
                    embeddedAuthor = one.author,
                    embeddedSeries = one.series,
                    embeddedVolumeNumber = one.volumeNumber
                )
            )
            if (volumeId != null && id in before.looseFiles) moveToVolume(id, volumeId)
        }
        if (one.progress != known?.progress) one.progress?.let { progress.save(it.toRow(id)) }
        for (new in one.bookmarks - known?.bookmarks.orEmpty().toSet()) {
            bookmarks.insert(
                BookmarkEntity(
                    fileId = id,
                    locatorJson = new.position.toString(),
                    label = new.label,
                    createdAt = new.createdAt
                )
            )
        }
        return id
    }

    /** Estaba ignorado o en la revisión. */
    private suspend fun moveToVolume(fileId: Long, volumeId: Long) {
        files.updateVolume(fileId, volumeId)
        files.updateIgnored(fileId, reason = null, at = null)
        database.reviewDao().markApproved(fileId, clock.now())
    }

    private fun LibraryFile.toMissingRow(volumeId: Long?) = BookFileEntity(
        volumeId = volumeId,
        // Todavía no está en este celular. La de verdad llega al encontrarlo por su huella.
        documentUri = "backup:$fingerprint",
        relativePath = name,
        fileName = name,
        format = format,
        sizeBytes = sizeBytes,
        lastModifiedAt = Instant.fromEpochMilliseconds(0),
        fingerprint = fingerprint,
        presence = FilePresence.MISSING,
        missingSince = clock.now(),
        ignoredReason = ignored?.reason,
        ignoredAt = ignored?.at,
        language = language,
        embeddedTitle = title,
        embeddedAuthor = author,
        embeddedSeries = series,
        embeddedVolumeNumber = volumeNumber,
        addedAt = addedAt
    )
}

private fun BookFileEntity.toLibraryFile(
    progress: ReadingProgressEntity?,
    bookmarks: List<BookmarkEntity>
) = LibraryFile(
    fingerprint = checkNotNull(fingerprint),
    name = fileName,
    format = format,
    sizeBytes = sizeBytes,
    language = language,
    title = embeddedTitle,
    author = embeddedAuthor,
    series = embeddedSeries,
    volumeNumber = embeddedVolumeNumber,
    addedAt = addedAt,
    ignored = ignoredReason?.let { LibraryIgnored(it, ignoredAt ?: addedAt) },
    progress = progress?.toLibraryProgress(),
    bookmarks =
        bookmarks.mapNotNull { row ->
            row.locatorJson.toJsonObject()?.let { LibraryBookmark(it, row.label, row.createdAt) }
        },
    localId = id
)

private fun ReadingProgressEntity.toLibraryProgress() = locatorJson.toJsonObject()?.let {
    LibraryProgress(
        position = it,
        returnPosition = returnLocatorJson?.toJsonObject(),
        progression = progression,
        activeReadingMs = activeReadingMs,
        updatedAt = updatedAt
    )
}

private fun LibraryProgress.toRow(fileId: Long) = ReadingProgressEntity(
    fileId = fileId,
    locatorJson = position.toString(),
    returnLocatorJson = returnPosition?.toString(),
    progression = progression,
    activeReadingMs = activeReadingMs,
    updatedAt = updatedAt
)

private fun String.toJsonObject(): JsonObject? = try {
    Json.decodeFromString(JsonObject.serializer(), this)
} catch (_: SerializationException) {
    null
}
