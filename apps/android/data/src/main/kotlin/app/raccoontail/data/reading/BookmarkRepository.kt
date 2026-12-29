package app.raccoontail.data.reading

import androidx.room.withTransaction
import app.raccoontail.data.book.LooseFiles
import app.raccoontail.data.book.toLocator
import app.raccoontail.data.database.BookmarkEntity
import app.raccoontail.data.database.RaccoonTailDatabase
import javax.inject.Inject
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import org.readium.r2.shared.publication.Locator

/** @property label el inicio de la frase marcada, o `null` si en la página no había texto. */
data class Bookmark(val id: Long, val locator: Locator, val label: String?, val createdAt: Instant)

/** Las páginas marcadas. Son de cada archivo: la edición española y la inglesa no las comparten. */
class BookmarkRepository @Inject constructor(
    private val database: RaccoonTailDatabase,
    private val files: LooseFiles,
    private val clock: Clock
) {
    private val dao = database.bookmarkDao()

    /** Los de [bookUri], en el orden del libro. */
    fun observe(bookUri: String): Flow<List<Bookmark>> = dao
        .observeByUri(bookUri)
        .distinctUntilChanged()
        .map { rows ->
            rows
                .mapNotNull { it.toBookmark() }
                .sortedWith(compareBy({ it.locator.locations.totalProgression ?: 0.0 }, { it.id }))
        }

    suspend fun add(bookUri: String, locator: Locator, label: String?) {
        database.withTransaction {
            dao.insert(
                BookmarkEntity(
                    fileId = files.findOrAdd(bookUri).id,
                    locatorJson = locator.toJSON().toString(),
                    label = label,
                    createdAt = clock.now()
                )
            )
        }
    }

    suspend fun remove(bookmarks: List<Bookmark>) = dao.delete(bookmarks.map { it.id })

    /** Devuelve los que se quitaron, tal como estaban. */
    suspend fun restore(bookUri: String, bookmarks: List<Bookmark>) = database.withTransaction {
        val fileId = files.findOrAdd(bookUri).id
        dao.insertMissing(
            bookmarks.map {
                BookmarkEntity(
                    id = it.id,
                    fileId = fileId,
                    locatorJson = it.locator.toJSON().toString(),
                    label = it.label,
                    createdAt = it.createdAt
                )
            }
        )
    }

    private fun BookmarkEntity.toBookmark(): Bookmark? =
        locatorJson.toLocator()?.let { Bookmark(id, it, label, createdAt) }
}
