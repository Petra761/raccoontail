package app.raccoontail.domain

import kotlin.time.Instant

/** Serie de prueba. Cada tomo recibe un identificador distinto, según su posición. */
internal fun series(
    vararg volumes: ShelfVolume,
    id: Long = 1,
    title: String = "Serie $id",
    kind: SeriesKind = SeriesKind.LIGHT_NOVEL,
    isFavorite: Boolean = false
) = ShelfSeries(
    id = id,
    title = title,
    otherTitles = emptyList(),
    kind = kind,
    isFavorite = isFavorite,
    volumes = volumes.mapIndexed { index, volume -> volume.copy(id = id * 100 + index) }
)

/** Tomo de prueba con un archivo. [readAt] y [addedAt] son momentos, en segundos. */
internal fun volume(
    number: Double?,
    status: ReadingStatus = ReadingStatus.PENDING,
    readAt: Long? = null,
    addedAt: Long? = null
) = ShelfVolume(
    id = 0,
    number = number,
    files = listOf(shelfFile(id = 1, readAt = readAt)),
    status = status,
    lastReadFileId = if (readAt == null) null else 1,
    addedAt = addedAt?.let(Instant::fromEpochSeconds)
)

internal fun shelfFile(
    id: Long,
    language: String? = null,
    readAt: Long? = null,
    isMissing: Boolean = false
) = ShelfFile(
    fileId = id,
    uri = "content://$id",
    fileName = "$id.epub",
    language = language,
    isMissing = isMissing,
    progression = readAt?.let { 0.5 },
    lastReadAt = readAt?.let(Instant::fromEpochSeconds),
    bookmarkCount = 0
)
