package app.raccoontail.shelf

import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume

// Medidas de una fila del estante, en dp.
internal const val ROW_COVER_WIDTH = 62
internal const val ROW_GAP = 7
internal const val ROW_SPINE_GAP = 2
internal const val ROW_MORE_WIDTH = 44
private const val SPINE_WIDTH = 18
private const val WIDEST_SPINE = 30

private const val MOST_SPINES = 5
private const val MOST_SPINES_WHEN_FINISHED = 10

/** Portadas que se ven siempre: la del tomo actual y la del siguiente. */
private const val FEWEST_COVERS = 2

/**
 * Qué se ve de una serie en su fila: primero [spines], de lomo, y después [covers], de frente.
 *
 * @property hiddenCount los tomos que no caben: el "+N" del final.
 */
data class ShelfRow(
    val spines: List<ShelfVolume>,
    val spineWidth: Int,
    val covers: List<ShelfVolume>,
    val hiddenCount: Int
)

/** Reparte los tomos de [series] en [width] dp. Con [showSpines], los leídos van de lomo. */
fun shelfRow(series: ShelfSeries, width: Int, showSpines: Boolean): ShelfRow {
    val volumes = series.volumes
    if (series.status == ReadingStatus.FINISHED) {
        return if (showSpines) finishedSpines(volumes, width) else lastCovers(volumes, width)
    }

    val current = volumes.indexOf(series.currentVolume)
    val ahead = volumes.drop(current)
    val read =
        if (showSpines) {
            volumes.take(current).filter { it.status == ReadingStatus.FINISHED }
        } else {
            emptyList()
        }
    // Los lomos ceden su sitio hasta que quepan las portadas que no pueden faltar.
    for (spineCount in minOf(read.size, MOST_SPINES) downTo 0) {
        val covers = coversThatFit(ahead.size, volumes.size, spineCount, width)
        if (covers >= minOf(FEWEST_COVERS, ahead.size) || spineCount == 0) {
            return ShelfRow(
                spines = read.takeLast(spineCount),
                spineWidth = SPINE_WIDTH,
                covers = ahead.take(covers),
                hiddenCount = volumes.size - spineCount - covers
            )
        }
    }
    error("La última vuelta, sin lomos, siempre devuelve la fila")
}

/** Cuántas portadas caben después de [spineCount] lomos. Siempre al menos una. */
private fun coversThatFit(available: Int, total: Int, spineCount: Int, width: Int): Int {
    val spines = if (spineCount == 0) 0 else spineCount * (SPINE_WIDTH + ROW_SPINE_GAP) + ROW_GAP
    return (available downTo 1).firstOrNull { covers ->
        // El "+N" solo ocupa sitio si queda algún tomo fuera.
        val more = if (total > spineCount + covers) ROW_GAP + ROW_MORE_WIDTH else 0
        spines + covers * ROW_COVER_WIDTH + (covers - 1) * ROW_GAP + more <= width
    } ?: 1
}

private fun finishedSpines(volumes: List<ShelfVolume>, width: Int): ShelfRow {
    val spines = volumes.takeLast(MOST_SPINES_WHEN_FINISHED)
    val hidden = volumes.size - spines.size
    val free = if (hidden > 0) width - ROW_GAP - ROW_MORE_WIDTH else width
    return ShelfRow(
        spines = spines,
        spineWidth = minOf(WIDEST_SPINE, free / spines.size - ROW_SPINE_GAP),
        covers = emptyList(),
        hiddenCount = hidden
    )
}

private fun lastCovers(volumes: List<ShelfVolume>, width: Int): ShelfRow {
    val covers = coversThatFit(volumes.size, volumes.size, spineCount = 0, width = width)
    return ShelfRow(emptyList(), SPINE_WIDTH, volumes.takeLast(covers), volumes.size - covers)
}
