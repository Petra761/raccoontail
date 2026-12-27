package app.raccoontail.shelf

import androidx.compose.runtime.Composable
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import app.raccoontail.R
import app.raccoontail.domain.ReadingStatus
import app.raccoontail.domain.ShelfSeries
import app.raccoontail.domain.ShelfVolume
import app.raccoontail.domain.formatVolume
import app.raccoontail.ui.currentLocale
import app.raccoontail.ui.formatPercent
import app.raccoontail.ui.volumeName

// Textos del estante que se repiten en sus vistas y en la ficha.

/** Ninguno de sus archivos está en su carpeta. */
val ShelfVolume.isMissing: Boolean get() = files.isNotEmpty() && files.all { it.isMissing }

@Composable
fun statusName(status: ReadingStatus): String = stringResource(
    when (status) {
        ReadingStatus.PENDING -> R.string.status_pending
        ReadingStatus.READING -> R.string.status_reading
        ReadingStatus.FINISHED -> R.string.status_finished
    }
)

/** "4,5", o `null` si el tomo no tiene número. */
@Composable
fun shortNumber(volume: ShelfVolume): String? =
    volume.number?.let { formatVolume(it, currentLocale()) }

/** "60 %", o "Sin empezar" si es un tomo pendiente del que no se ha leído nada. */
@Composable
fun progressText(volume: ShelfVolume): String {
    val progression = volume.progression ?: 0.0
    return if (volume.status == ReadingStatus.PENDING && progression == 0.0) {
        stringResource(R.string.shelf_not_started)
    } else {
        formatPercent(progression)
    }
}

/** "Tomo 2 · 60 %" o, si es un libro suelto, "60 %". */
@Composable
fun volumeProgress(volume: ShelfVolume): String {
    val progress = progressText(volume)
    val number = shortNumber(volume) ?: return progress
    return stringResource(R.string.main_volume_progress, number, progress)
}

/** Por dónde va una serie, en corto: "Tomo 2 de 8", "8 tomos", "Terminado" o, suelto, su estado. */
@Composable
fun seriesProgress(series: ShelfSeries): String {
    if (series.isStandalone || series.status == ReadingStatus.FINISHED) {
        return statusName(series.status)
    }
    val count = series.volumes.size
    val number = shortNumber(series.currentVolume)
    return if (series.status == ReadingStatus.PENDING || number == null) {
        pluralStringResource(R.plurals.shelf_volumes, count, count)
    } else {
        stringResource(R.string.shelf_volume_of, number, count)
    }
}

/** Lo que TalkBack dice de una portada: "Serie, Tomo 2, Leyendo, 60 %". */
@Composable
fun volumeDescription(series: ShelfSeries, volume: ShelfVolume): String = listOfNotNull(
    series.title,
    volumeName(volume.number, withoutNumber = "").ifEmpty { null },
    statusName(volume.status),
    volume.progression
        ?.takeIf { volume.status == ReadingStatus.READING }
        ?.let { formatPercent(it) },
    if (volume.isMissing) stringResource(R.string.series_missing_file) else null
).joinToString()
