package app.raccoontail.domain.backup

import app.raccoontail.domain.BookFormat
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType
import kotlin.time.Instant
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put

// Colecciones de prueba. Los momentos son segundos: 10 es posterior a 5.

internal fun at(seconds: Long) = Instant.fromEpochSeconds(seconds)

internal fun series(
    title: String,
    vararg volumes: LibraryVolume,
    kind: SeriesKind = SeriesKind.LIGHT_NOVEL,
    work: CatalogWork? = null,
    localId: Long? = null
) = LibrarySeries(
    kind = kind,
    title = title,
    addedAt = at(1),
    work = work,
    volumes = volumes.toList(),
    localId = localId
)

internal fun volume(number: Double?, vararg files: LibraryFile, localId: Long? = null) =
    LibraryVolume(number = number, addedAt = at(1), files = files.toList(), localId = localId)

internal fun file(
    fingerprint: String,
    progress: LibraryProgress? = null,
    bookmarks: List<LibraryBookmark> = emptyList(),
    localId: Long? = null
) = LibraryFile(
    fingerprint = fingerprint,
    name = "$fingerprint.epub",
    format = BookFormat.EPUB,
    sizeBytes = 100,
    addedAt = at(1),
    progress = progress,
    bookmarks = bookmarks,
    localId = localId
)

/** Leído hasta [percent] en el momento [readAt]. */
internal fun progress(percent: Int, readAt: Long) = LibraryProgress(
    position = position(percent),
    progression = percent / 100.0,
    updatedAt = at(readAt)
)

internal fun bookmark(percent: Int, label: String? = null) =
    LibraryBookmark(position(percent), label, at(1))

private fun position(percent: Int) = buildJsonObject {
    put("href", "cap1.xhtml")
    put("locations", buildJsonObject { put("progression", JsonPrimitive(percent)) })
}

internal fun work(id: String, title: String, source: CatalogSource = CatalogSource.ANILIST) =
    CatalogWork(
        source = source,
        externalId = id,
        kind = SeriesKind.LIGHT_NOVEL,
        titles = listOf(CatalogTitle(title, TitleType.ROMAJI))
    )
