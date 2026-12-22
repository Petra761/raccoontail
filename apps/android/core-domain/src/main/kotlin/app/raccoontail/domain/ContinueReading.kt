package app.raccoontail.domain

/**
 * Una tarjeta de "Continúa leyendo".
 *
 * @property volume tomo que se abre al tocarla.
 * @property next tomo que viene después, si el usuario lo tiene.
 */
data class ContinueReading(val series: Series, val volume: Volume, val next: Volume?)

/** Las series en curso, con la leída más recientemente primero. */
fun continueReading(series: List<Series>): List<ContinueReading> = series
    .mapNotNull { it.toContinueReading() }
    // La fecha es de toda la serie: si se acaba de terminar un tomo, el siguiente aún
    // no tiene la suya.
    .sortedByDescending { card -> card.series.volumes.mapNotNull { it.lastReadAt }.maxOrNull() }

private fun Series.toContinueReading(): ContinueReading? {
    val volume = volumeInProgress() ?: volumeAfterLastFinished() ?: return null
    return ContinueReading(series = this, volume = volume, next = volumeAfter(volume))
}

/** El tomo en lectura. Si hay varios, el que se leyó más recientemente. */
private fun Series.volumeInProgress(): Volume? = orderedVolumes
    .filter { it.status == ReadingStatus.READING }
    .maxWithOrNull(compareBy(nullsFirst()) { it.lastReadAt })

/** El que sigue al terminado de número más alto. */
private fun Series.volumeAfterLastFinished(): Volume? = orderedVolumes
    .lastOrNull { it.status == ReadingStatus.FINISHED && it.number != null }
    ?.let(::volumeAfter)
