package app.raccoontail.catalog

import kotlin.time.Duration
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.delay
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock

/** Hace las consultas de una en una y deja pasar [interval] entre ellas. */
class RequestPacer(
    private val interval: Duration,
    private val timeSource: TimeSource = TimeSource.Monotonic
) {
    // Solo una consulta a la vez puede tener el turno; las demás esperan aquí.
    private val turn = Mutex()
    private var lastFinished: TimeMark? = null

    suspend fun <T> run(request: suspend () -> T): T = turn.withLock {
        lastFinished?.let { delay(interval - it.elapsedNow()) }
        try {
            request()
        } finally {
            lastFinished = timeSource.markNow()
        }
    }
}
