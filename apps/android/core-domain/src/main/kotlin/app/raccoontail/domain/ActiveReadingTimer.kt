package app.raccoontail.domain

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.TimeMark
import kotlin.time.TimeSource

/** Pasado este tiempo sin cambiar de página, se da por hecho que ya no se está leyendo. */
private val LONGEST_PAGE = 1.minutes

/** Cuenta el tiempo de lectura activa. Lo usan el lector, por página, y la voz, por frase. */
class ActiveReadingTimer(private val timeSource: TimeSource) {
    /** Cuándo empezó la página actual, o `null` si no se está leyendo. */
    private var pageStartedAt: TimeMark? = null
    private var counted = Duration.ZERO

    /** Empieza una página o una frase nueva. */
    fun onTurned() {
        countPage()
        pageStartedAt = timeSource.markNow()
    }

    /** Se dejó de leer: pantalla apagada, lector cerrado o voz en pausa. */
    fun onPaused() {
        countPage()
        pageStartedAt = null
    }

    /** Lo contado desde la última vez que se llamó. La página en curso se cuenta al pasarla. */
    fun take(): Duration = counted.also { counted = Duration.ZERO }

    private fun countPage() {
        val elapsed = pageStartedAt?.elapsedNow() ?: return
        counted += minOf(elapsed, LONGEST_PAGE)
    }
}
