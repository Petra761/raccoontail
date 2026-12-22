package app.raccoontail.domain

import kotlin.time.Instant

/** Serie de prueba. Cada tomo recibe un identificador distinto, según su posición. */
internal fun series(vararg volumes: Volume, id: Long = 1) = Series(
    id = id,
    kind = SeriesKind.LIGHT_NOVEL,
    primaryTitle = "Serie $id",
    volumes = volumes.mapIndexed { index, volume -> volume.copy(id = id * 100 + index) }
)

/** Tomo de prueba. [readAt] es el momento de la última lectura, en segundos. */
internal fun volume(
    number: Double?,
    status: ReadingStatus = ReadingStatus.PENDING,
    readAt: Long? = null
) = Volume(
    id = 0,
    number = number,
    title = null,
    status = status,
    lastReadAt = readAt?.let(Instant::fromEpochSeconds)
)
