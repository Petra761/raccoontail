package app.raccoontail.domain.backup

import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.CoverSource
import app.raccoontail.domain.SeriesByTitle
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.TitleType
import app.raccoontail.domain.findWorkOrTitle
import app.raccoontail.domain.titleKey
import kotlin.time.Instant

/**
 * Suma [backup] a la colección [local]. Las reglas están en docs/sincronizacion-y-respaldo.md,
 * sección "Importar sobre datos que ya existen". Nunca quita nada, y repetirlo no cambia nada.
 *
 * Lo que ya estaba conserva su `localId`; lo que se agrega lo tiene en `null`.
 *
 * @param now una fecha posterior es de un reloj adelantado: cuenta como esta.
 */
fun mergeLibraries(local: Library, backup: Library, now: Instant): Library =
    LibraryMerger(local).merge(backup.notAfter(now))

private class LibraryMerger(local: Library) {
    private val series = local.series.toMutableList()
    private val loose = local.looseFiles.toMutableList()

    fun merge(backup: Library): Library {
        backup.series.filter { it.volumes.isNotEmpty() }.forEach(::addSeries)
        backup.looseFiles.forEach(::addLooseFile)
        return Library(series.toList(), loose.toList())
    }

    private fun addSeries(incoming: LibrarySeries) {
        var index = findSeries(incoming)
        if (index == null) {
            series += incoming.copy(volumes = emptyList())
            index = series.lastIndex
        } else {
            series[index] = series[index].joinedWith(incoming)
        }
        incoming.volumes.forEach { addVolume(index, it) }
    }

    /** La de su obra o su título y, si se llama de otra forma, la que tiene uno de sus archivos. */
    private fun findSeries(incoming: LibrarySeries): Int? {
        val works = (series.map { it.work } + incoming.work).filterNotNull().distinctBy { it.key }
        fun idOf(work: CatalogWork?) =
            work?.let { one -> works.indexOfFirst { it.key == one.key }.toLong() }

        val shelf =
            series.mapIndexed { index, one ->
                ShelfSeries(
                    id = index.toLong(),
                    title = one.title,
                    otherTitles = one.otherTitles.map { it.text },
                    volumes = emptyList(),
                    kind = one.kind,
                    catalogEntryId = idOf(one.work),
                    catalogSource = one.work?.source
                )
            }
        val work = incoming.work
        val sameName =
            if (work == null) {
                SeriesByTitle(shelf).find(incoming.title, incoming.kind)
            } else {
                shelf.findWorkOrTitle(checkNotNull(idOf(work)), work, incoming.title)
            }
        return sameName?.id?.toInt()
            ?: incoming.volumes.firstNotNullOfOrNull { placeOfFiles(it) }?.seriesIndex
    }

    private fun addVolume(seriesIndex: Int, incoming: LibraryVolume) {
        // Manda la huella: el usuario pudo poner el archivo en otro tomo.
        val place = placeOfFiles(incoming) ?: placeOfNumber(seriesIndex, incoming.number)
        val files = incoming.files.mapNotNull(::placeFile)
        if (place == null) {
            // Un tomo cuyos archivos ya no estaban en el respaldo también es del usuario.
            val new = incoming.copy(files = files)
            series[seriesIndex] =
                series[seriesIndex].run { copy(volumes = volumes + new) }
        } else {
            update(place) { it.copy(files = it.files + files).joinedWith(incoming) }
        }
    }

    /** Une el archivo con el que ya está en un tomo o, si no está en ninguno, lo devuelve. */
    private fun placeFile(incoming: LibraryFile): LibraryFile? {
        val place = placeOf(incoming.fingerprint)
        if (place != null) {
            update(place) { volume ->
                volume.copy(files = volume.files.joining(incoming))
            }
            return null
        }
        // Estaba en la revisión o ignorado: entra en su tomo.
        val known = loose.find { it.fingerprint == incoming.fingerprint }
        loose.remove(known)
        return (known?.joinedWith(incoming) ?: incoming).copy(ignored = null)
    }

    private fun addLooseFile(incoming: LibraryFile) {
        val place = placeOf(incoming.fingerprint)
        val index = loose.indexOfFirst { it.fingerprint == incoming.fingerprint }
        when {
            place != null -> update(place) { it.copy(files = it.files.joining(incoming)) }
            index >= 0 -> loose[index] = loose[index].joinedWith(incoming)
            else -> loose += incoming
        }
    }

    private fun placeOfFiles(volume: LibraryVolume): Place? =
        volume.files.firstNotNullOfOrNull { placeOf(it.fingerprint) }

    private fun placeOf(fingerprint: String): Place? =
        findPlace { _, volume -> volume.files.any { it.fingerprint == fingerprint } }

    private fun placeOfNumber(seriesIndex: Int, number: Double?): Place? =
        findPlace { index, volume -> index == seriesIndex && volume.number == number }

    private fun findPlace(matches: (Int, LibraryVolume) -> Boolean): Place? {
        series.forEachIndexed { seriesIndex, one ->
            val volumeIndex = one.volumes.indexOfFirst { matches(seriesIndex, it) }
            if (volumeIndex >= 0) return Place(seriesIndex, volumeIndex)
        }
        return null
    }

    private fun update(place: Place, change: (LibraryVolume) -> LibraryVolume) {
        val one = series[place.seriesIndex]
        val volumes = one.volumes.toMutableList()
        volumes[place.volumeIndex] = change(volumes[place.volumeIndex])
        series[place.seriesIndex] = one.copy(volumes = volumes)
    }

    private class Place(val seriesIndex: Int, val volumeIndex: Int)
}

private val CatalogWork.key get() = source to externalId

/** El nombre y la obra que ya tenía se quedan. */
private fun LibrarySeries.joinedWith(incoming: LibrarySeries): LibrarySeries {
    val known = (otherTitles.map { it.text } + title).map(::titleKey).toSet()
    val newTitles =
        (incoming.otherTitles + incoming.mainTitle)
            .distinctBy { titleKey(it.text) }
            .filter { titleKey(it.text) !in known }
    return copy(
        otherTitles = otherTitles + newTitles,
        authors = authors.ifEmpty { incoming.authors },
        isFavorite = isFavorite || incoming.isFavorite,
        work = work ?: incoming.work
    )
}

private val LibrarySeries.mainTitle
    get() = LibraryTitle(title, TitleType.OTHER)

/** Los archivos ya tienen que estar juntos: de ellos sale cuál se leyó el último. */
private fun LibraryVolume.joinedWith(incoming: LibraryVolume): LibraryVolume {
    val withStatus = if (incoming.hasNewerStatusThan(this)) incoming else this
    val lastRead =
        listOfNotNull(lastReadFile, incoming.lastReadFile)
            .mapNotNull { fingerprint -> files.find { it.fingerprint == fingerprint } }
            .maxByOrNull { it.progress?.updatedAt ?: Instant.DISTANT_PAST }
    return copy(
        title = title ?: incoming.title,
        status = withStatus.status,
        isStatusManual = withStatus.isStatusManual,
        statusChangedAt = withStatus.statusChangedAt,
        lastReadFile = lastRead?.fingerprint ?: lastReadFile,
        cover = latestCover(cover, incoming.cover)
    )
}

/** Sin fecha pierde frente a uno con fecha. A igual fecha, gana el más avanzado. */
private fun LibraryVolume.hasNewerStatusThan(other: LibraryVolume): Boolean {
    val changedAt = statusChangedAt ?: Instant.DISTANT_PAST
    val otherChangedAt = other.statusChangedAt ?: Instant.DISTANT_PAST
    return when {
        status == other.status -> false
        changedAt != otherChangedAt -> changedAt > otherChangedAt
        else -> status > other.status
    }
}

/**
 * Una elegida por el usuario gana a las demás; entre dos elegidas, la última. La que no trae su
 * imagen pierde siempre frente a una que sí.
 */
private fun latestCover(local: LibraryCover?, incoming: LibraryCover?): LibraryCover? {
    if (local == null || incoming == null) return local ?: incoming
    if ((local.path == null) != (incoming.path == null)) {
        return if (local.path == null) incoming else local
    }
    val incomingWins =
        incoming.source == CoverSource.USER &&
            (local.source != CoverSource.USER || incoming.chosenOrPast > local.chosenOrPast)
    return if (incomingWins) incoming else local
}

private val LibraryCover.chosenOrPast get() = chosenAt ?: Instant.DISTANT_PAST

private fun List<LibraryFile>.joining(incoming: LibraryFile) =
    map { if (it.fingerprint == incoming.fingerprint) it.joinedWith(incoming) else it }

private fun LibraryFile.joinedWith(incoming: LibraryFile) = copy(
    language = language ?: incoming.language,
    title = title ?: incoming.title,
    author = author ?: incoming.author,
    series = series ?: incoming.series,
    volumeNumber = volumeNumber ?: incoming.volumeNumber,
    progress = latestProgress(progress, incoming.progress),
    bookmarks =
        bookmarks +
            incoming.bookmarks.filter { new -> bookmarks.none { it.isSamePlace(new) } }
)

/** Gana el más reciente, y no el más avanzado: el usuario pudo empezar otra vez. */
private fun latestProgress(local: LibraryProgress?, incoming: LibraryProgress?): LibraryProgress? {
    if (local == null || incoming == null) return local ?: incoming
    val incomingWins =
        when {
            local.position == incoming.position -> false
            incoming.updatedAt != local.updatedAt -> incoming.updatedAt > local.updatedAt
            else -> incoming.progression > local.progression
        }
    return if (incomingWins) incoming else local
}

private fun Library.notAfter(now: Instant): Library = copy(
    series =
        series.map { one ->
            one.copy(
                addedAt = minOf(one.addedAt, now),
                volumes =
                    one.volumes.map { volume ->
                        volume.copy(
                            addedAt = minOf(volume.addedAt, now),
                            statusChangedAt = volume.statusChangedAt?.let { minOf(it, now) },
                            cover =
                                volume.cover?.let { cover ->
                                    cover.copy(chosenAt = cover.chosenAt?.let { minOf(it, now) })
                                },
                            files = volume.files.map { it.notAfter(now) }
                        )
                    }
            )
        },
    looseFiles = looseFiles.map { it.notAfter(now) }
)

private fun LibraryFile.notAfter(now: Instant) = copy(
    addedAt = minOf(addedAt, now),
    progress = progress?.let { it.copy(updatedAt = minOf(it.updatedAt, now)) }
)
