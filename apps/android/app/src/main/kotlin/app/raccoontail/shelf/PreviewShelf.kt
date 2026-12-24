package app.raccoontail.shelf

import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.ShelfFile
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume

/** Un estante inventado para las vistas previas: en curso, terminada, larga y un libro suelto. */
internal fun previewShelf(): List<ShelfSeries> = listOf(
    previewSeries(1, "Serie de ejemplo A", 0x1E6E78, volumeCount = 8, finished = 1, reading = 0.6),
    previewSeries(2, "Una serie de ejemplo con un título muy largo", 0x7A1E2E, 6, finished = 3),
    previewSeries(3, "Serie terminada", 0x3A3E4A, volumeCount = 10, finished = 10),
    previewSeries(4, "Libro suelto", 0x5B3F8C, volumeCount = 1, numbered = false)
)

private fun previewSeries(
    id: Long,
    title: String,
    color: Int,
    volumeCount: Int,
    finished: Int = 0,
    reading: Double? = null,
    numbered: Boolean = true
) = ShelfSeries(
    id = id,
    title = title,
    otherTitles = emptyList(),
    kind = SeriesKind.LIGHT_NOVEL,
    secondTitle = "Example Series".takeIf { numbered },
    authors = listOf("Autor de ejemplo"),
    isFavorite = id == 1L,
    volumes =
        List(volumeCount) { index ->
            val status =
                when {
                    index < finished -> ReadingStatus.FINISHED
                    index == finished && reading != null -> ReadingStatus.READING
                    else -> ReadingStatus.PENDING
                }
            val fileId = id * 100 + index
            ShelfVolume(
                id = fileId,
                number = if (numbered) index + 1.0 else null,
                files =
                    listOf(
                        ShelfFile(
                            fileId = fileId,
                            uri = "$fileId",
                            fileName = "$title ${index + 1}.epub",
                            language = "es",
                            // El último de la serie larga: así se ve uno que falta.
                            isMissing = id == 2L && index == volumeCount - 1,
                            progression = reading.takeIf { status == ReadingStatus.READING },
                            lastReadAt = null,
                            bookmarkCount = 0
                        )
                    ),
                status = status,
                lastReadFileId = fileId,
                spineColor = color
            )
        }
)
