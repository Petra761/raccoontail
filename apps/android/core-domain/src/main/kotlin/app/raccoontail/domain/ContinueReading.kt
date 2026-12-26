package app.raccoontail.domain

/**
 * Una tarjeta de "Continúa leyendo".
 *
 * @property volume tomo que se abre al tocarla.
 * @property next tomo que viene después, si el usuario lo tiene.
 */
data class ContinueReading(val series: ShelfSeries, val volume: ShelfVolume, val next: ShelfVolume?)

/** Las series en curso, con la leída más recientemente primero. */
fun continueReading(series: List<ShelfSeries>): List<ContinueReading> = series
    .mapNotNull { it.toContinueReading() }
    // La fecha es de toda la serie: si se acaba de terminar un tomo, el siguiente aún
    // no tiene la suya.
    .sortedByDescending { card -> card.series.volumes.mapNotNull { it.lastReadAt }.maxOrNull() }

private fun ShelfSeries.toContinueReading(): ContinueReading? {
    val volume = readingVolume ?: upNext ?: return null
    return ContinueReading(series = this, volume = volume, next = volumeAfter(volume))
}
