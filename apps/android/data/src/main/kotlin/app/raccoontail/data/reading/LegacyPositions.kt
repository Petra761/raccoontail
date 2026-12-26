package app.raccoontail.data.reading

import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.room.withTransaction
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.data.database.ReadingProgressEntity
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first

/**
 * Pasa a la base de datos las posiciones que la versión 0.1.0 guardaba en DataStore,
 * para que nadie pierda su página al actualizar.
 */
class LegacyPositions @Inject constructor(
    @param:LegacyReadingStorage private val storage: DataStore<Preferences>,
    private val database: RaccoonTailDatabase,
    private val files: LooseFiles,
    private val clock: Clock
) {
    /**
     * Copia lo que haya y vacía el almacenamiento anterior. Si la app se cierra a
     * medias, la próxima vez se repite sin pisar lo que se haya leído después.
     */
    suspend fun moveToDatabase() {
        val saved = storage.data.first()
        if (saved.asMap().isEmpty()) return

        saved.asMap().keys
            .map { it.name }
            .filter { it.startsWith(POSITION_PREFIX) }
            .forEach { key -> copyBook(saved, bookUri = key.removePrefix(POSITION_PREFIX)) }

        storage.edit { it.clear() }
    }

    private suspend fun copyBook(saved: Preferences, bookUri: String) {
        val locatorJson = saved[stringPreferencesKey(POSITION_PREFIX + bookUri)] ?: return
        val locator = locatorJson.toLocator() ?: return
        val isLastBook = saved[LAST_BOOK_URI] == bookUri

        database.withTransaction {
            val file = files.findOrAdd(bookUri)
            val progress = database.readingProgressDao()
            if (progress.byFile(file.id) != null) return@withTransaction
            progress.save(
                ReadingProgressEntity(
                    fileId = file.id,
                    locatorJson = locatorJson,
                    returnLocatorJson = saved[stringPreferencesKey(RETURN_PREFIX + bookUri)],
                    progression = locator.locations.totalProgression ?: 0.0,
                    // No se guardaba cuándo se leyó cada libro, solo cuál fue el último.
                    updatedAt =
                        if (isLastBook) clock.now() else Instant.fromEpochMilliseconds(0)
                )
            )
            val title = saved[LAST_BOOK_TITLE]
            if (isLastBook && title != null) {
                database.bookFileDao().updateTitle(file.id, title)
            }
        }
    }

    private companion object {
        const val POSITION_PREFIX = "position:"
        const val RETURN_PREFIX = "return_position:"
        val LAST_BOOK_URI = stringPreferencesKey("last_book_uri")
        val LAST_BOOK_TITLE = stringPreferencesKey("last_book_title")
    }
}
