package app.raccoontail.data.reading

import androidx.room.withTransaction
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.database.BookFileEntity
import app.raccoontail.data.database.IgnoreReason
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReadingProgressEntity
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.time.Clock
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import org.readium.r2.shared.publication.Locator

/** Último libro leído, para ofrecer "Seguir leyendo". */
data class LastBook(val uri: String, val title: String)

/**
 * Recuerda en qué página quedó cada libro. Lo usan a la vez el lector y la voz, así que
 * toda la app comparte uno solo.
 */
@Singleton
class ReadingPositionRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val files: LooseFiles,
    private val legacyPositions: LegacyPositions,
    private val clock: Clock
) {
    private val progressDao = database.readingProgressDao()

    /**
     * Deja pasar una operación a la vez, en el orden en que se piden: así, la última
     * página que se guarda es la última que se vio.
     */
    private val turn = Mutex()
    private var legacyMoved = false

    /** Libro con la lectura más reciente, en pantalla o en voz alta. */
    val lastBook: Flow<LastBook?> =
        flow {
            inTurn { }
            // La voz guarda cada pocos segundos: solo se avisa si cambia el libro.
            emitAll(progressDao.observeLastBook().distinctUntilChanged())
        }

    /**
     * Trae lo que guardó la versión 0.1.0, si falta. Hay que hacerlo al abrir la app: la
     * revisión de carpetas reconoce por ahí los libros que ya se estaban leyendo.
     */
    suspend fun moveLegacyPositions() = inTurn { }

    /** Posición guardada de [bookUri], o `null` si nunca se abrió. */
    suspend fun position(bookUri: String): Locator? =
        inTurn { savedProgress(bookUri)?.locatorJson?.toLocator() }

    suspend fun savePosition(bookUri: String, locator: Locator) = inTurn {
        database.withTransaction { save(files.findOrAdd(bookUri), locator) }
    }

    /**
     * Por dónde va la voz. Puede llegar cuando el libro ya se quitó de la biblioteca: entonces
     * no se guarda, salvo que se haya vuelto a abrir en el lector.
     */
    suspend fun saveVoicePosition(bookUri: String, locator: Locator) = inTurn {
        database.withTransaction {
            val file = files.findOrAdd(bookUri)
            val isRemoved = file.ignoredReason == IgnoreReason.REMOVED_FROM_LIBRARY
            if (!isRemoved || progressDao.byFile(file.id) != null) save(file, locator)
        }
    }

    private suspend fun save(file: BookFileEntity, locator: Locator) {
        val previous = progressDao.byFile(file.id)
        progressDao.save(newProgress(file, locator, previous))
        // El tomo muestra el progreso del último archivo que se leyó de él.
        file.volumeId?.let { database.seriesDao().updateLastReadFile(it, file.id) }
    }

    /**
     * Página en la que se estaba antes de saltar a otra parte de [bookUri], o `null`
     * si no hay ningún salto que deshacer.
     */
    suspend fun returnPosition(bookUri: String): Locator? =
        inTurn { savedProgress(bookUri)?.returnLocatorJson?.toLocator() }

    /** Guarda la página a la que volver. Con `null` la olvida. */
    suspend fun saveReturnPosition(bookUri: String, locator: Locator?) = inTurn {
        database.withTransaction {
            val file = files.findOrAdd(bookUri)
            val current =
                progressDao.byFile(file.id)
                    // Sin posición guardada, la única página conocida es a la que volver.
                    ?: locator?.let { newProgress(file, it, previous = null) }
                    ?: return@withTransaction
            progressDao.save(current.copy(returnLocatorJson = locator?.toJSON()?.toString()))
        }
    }

    /** Guarda el título que trae el libro por dentro y lo que Android sabe del archivo. */
    suspend fun saveBookDetails(bookUri: String, title: String) {
        inTurn { database.bookFileDao().updateTitle(files.findOrAdd(bookUri).id, title) }
        // Fuera del turno: si tarda, los demás libros no esperan.
        files.updateDetails(bookUri)
    }

    private fun newProgress(
        file: BookFileEntity,
        locator: Locator,
        previous: ReadingProgressEntity?
    ) = ReadingProgressEntity(
        fileId = file.id,
        locatorJson = locator.toJSON().toString(),
        returnLocatorJson = previous?.returnLocatorJson,
        // La voz no siempre sabe cuánto va del libro: se conserva lo último conocido.
        progression = locator.locations.totalProgression ?: previous?.progression ?: 0.0,
        activeReadingMs = previous?.activeReadingMs ?: 0,
        updatedAt = clock.now()
    )

    private suspend fun savedProgress(bookUri: String): ReadingProgressEntity? =
        database.bookFileDao().byUri(bookUri)?.let { file -> progressDao.byFile(file.id) }

    /** Espera su turno y, la primera vez, trae lo que guardó la versión 0.1.0. */
    private suspend fun <T> inTurn(block: suspend () -> T): T = turn.withLock {
        if (!legacyMoved) {
            legacyPositions.moveToDatabase()
            legacyMoved = true
        }
        block()
    }
}
