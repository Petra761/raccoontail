package app.raccoontail.data.database

import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import kotlin.time.Instant

/** Filas de prueba, con lo mínimo que exige cada tabla. */
internal fun seriesRow(title: String = "Make Heroine ga Oosugiru!") = SeriesEntity(
    kind = SeriesKind.LIGHT_NOVEL,
    primaryTitle = title,
    createdAt = Instant.fromEpochSeconds(1)
)

internal fun volumeRow(
    seriesId: Long,
    number: Double?,
    status: ReadingStatus = ReadingStatus.PENDING,
    lastReadFileId: Long? = null
) = VolumeEntity(
    seriesId = seriesId,
    number = number,
    readingStatus = status,
    lastReadFileId = lastReadFileId,
    createdAt = Instant.fromEpochSeconds(1)
)

/** Archivo suelto: sin carpeta vigilada ni huella. */
internal fun fileRow(uri: String = "content://libro-1", volumeId: Long? = null) = BookFileEntity(
    volumeId = volumeId,
    documentUri = uri,
    relativePath = "libro.epub",
    fileName = "libro.epub",
    format = BookFormat.EPUB,
    sizeBytes = 100,
    lastModifiedAt = Instant.fromEpochSeconds(1),
    addedAt = Instant.fromEpochSeconds(1)
)

internal fun progressRow(fileId: Long, readAt: Instant) = ReadingProgressEntity(
    fileId = fileId,
    locatorJson = "{}",
    progression = 0.5,
    updatedAt = readAt
)
