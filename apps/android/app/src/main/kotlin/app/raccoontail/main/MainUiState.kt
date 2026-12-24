package app.raccoontail.main

import app.raccoontail.data.folders.WatchedFolder
import app.raccoontail.folders.ScanProgress
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.time.TimeMark
import kotlin.time.TimeSource
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.transformLatest

/** Qué ocupa la pantalla principal según las carpetas del usuario. */
sealed interface MainContent {
    /** Aún no se sabe qué hay guardado. Dura un instante: no se muestra nada. */
    data object Loading : MainContent

    /** Primera vez (V02). */
    data object NoFolders : MainContent

    /** Primera revisión en curso (V03). Con [total] en 0 aún no se sabe cuántos hay. */
    data class FirstScan(val folderName: String, val done: Int, val total: Int) : MainContent

    /** Carpeta sin EPUB (V04). [folderName] es `null` si hay varias carpetas. */
    data class NoBooks(val folderName: String?) : MainContent

    /**
     * Uso normal (V01).
     *
     * @property newBookCount libros nuevos por revisar.
     * @property suggestionCount series del estante para las que se encontró una obra.
     * @property folderWithoutAccess una carpeta que ya no se puede leer, para avisar.
     */
    data class Library(
        val newBookCount: Int = 0,
        val suggestionCount: Int = 0,
        val folderWithoutAccess: String? = null
    ) : MainContent {
        /** Lo que anuncia el aviso de revisión, o `null` si no hay nada por revisar. */
        val reviewNotice: ReviewNotice?
            get() = when {
                newBookCount > 0 -> ReviewNotice.NewBooks(newBookCount)
                suggestionCount > 0 -> ReviewNotice.Suggestions(suggestionCount)
                else -> null
            }
    }
}

/** Qué espera en la revisión. Los libros nuevos van primero: sin aprobar no se ven. */
sealed interface ReviewNotice {
    val count: Int

    data class NewBooks(override val count: Int) : ReviewNotice

    data class Suggestions(override val count: Int) : ReviewNotice
}

/** Una serie en curso, para su tarjeta de "Continúa leyendo". */
data class ReadingSeries(
    val seriesId: Long,
    val title: String,
    val volumeNumber: Int,
    /** Parte leída del tomo, de 0 a 1. */
    val progress: Float
)

/** Decide qué mostrar. [folders] es `null` mientras se leen de la base de datos. */
fun mainContent(
    folders: List<WatchedFolder>?,
    newBookCount: Int,
    suggestionCount: Int,
    progress: ScanProgress
): MainContent {
    if (folders == null) return MainContent.Loading
    if (folders.isEmpty()) return MainContent.NoFolders

    val hasBooks = folders.any { it.bookCount > 0 }
    val firstTime = folders.none { it.lastScannedAt != null }
    val unscanned = folders.find { it.hasAccess && it.lastScannedAt == null }
    if (unscanned != null && (firstTime || !hasBooks)) return firstScan(unscanned, progress)

    val withoutAccess = folders.find { !it.hasAccess }
    if (!hasBooks && withoutAccess == null) {
        return MainContent.NoBooks(folders.singleOrNull()?.name)
    }
    return MainContent.Library(newBookCount, suggestionCount, withoutAccess?.name)
}

private fun firstScan(folder: WatchedFolder, progress: ScanProgress) = when (progress) {
    is ScanProgress.Checking ->
        MainContent.FirstScan(progress.folderName, progress.done, progress.total)

    is ScanProgress.Listing -> MainContent.FirstScan(progress.folderName, done = 0, total = 0)

    is ScanProgress.Idle -> MainContent.FirstScan(folder.name, done = 0, total = 0)
}

private val SCAN_APPEARS_AFTER = 1.seconds
private val SCAN_STAYS_AT_LEAST = 500.milliseconds

/**
 * Evita que la primera revisión parpadee: aparece si dura más de 1 segundo y, si aparece, se
 * queda al menos medio.
 */
@OptIn(ExperimentalCoroutinesApi::class)
internal fun Flow<MainContent>.withoutFlicker(
    timeSource: TimeSource = TimeSource.Monotonic
): Flow<MainContent> = flow {
    var startedAt: TimeMark? = null
    var shownAt: TimeMark? = null
    // transformLatest: si llega algo nuevo durante una espera, la espera anterior se deja.
    emitAll(
        transformLatest { content ->
            if (content is MainContent.FirstScan) {
                val started = startedAt ?: timeSource.markNow().also { startedAt = it }
                delay(SCAN_APPEARS_AFTER - started.elapsedNow())
                if (shownAt == null) shownAt = timeSource.markNow()
            } else {
                shownAt?.let { delay(SCAN_STAYS_AT_LEAST - it.elapsedNow()) }
                startedAt = null
                shownAt = null
            }
            emit(content)
        }
    )
}
