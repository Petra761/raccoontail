package app.raccoontail.data.reading

import androidx.datastore.preferences.core.PreferenceDataStoreFactory
import java.io.File
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

class ReadingPositionRepositoryTest {
    @get:Rule
    val folder = TemporaryFolder()

    private val storageFile by lazy { File(folder.root, "reading.preferences_pb") }

    @Test
    fun `un libro nunca abierto no tiene posicion`() = runTest {
        withRepository { repository ->
            assertNull(repository.position("content://libro-1"))
            assertNull(repository.lastBook.first())
        }
    }

    @Test
    fun `cada libro conserva su propia posicion`() = runTest {
        withRepository { repository ->
            repository.savePosition("content://libro-1", "posición 1")
            repository.savePosition("content://libro-2", "posición 2")
            repository.savePosition("content://libro-1", "posición 1 nueva")

            assertEquals("posición 1 nueva", repository.position("content://libro-1"))
            assertEquals("posición 2", repository.position("content://libro-2"))
        }
    }

    @Test
    fun `la posicion y el ultimo libro sobreviven a cerrar la app`() = runTest {
        val book = LastBook(uri = "content://libro-1", title = "Tomo 1")
        withRepository { repository ->
            repository.savePosition(book.uri, "posición 1")
            repository.saveLastBook(book)
        }

        // Otro repositorio sobre el mismo archivo equivale a volver a abrir la app.
        withRepository { reopened ->
            assertEquals("posición 1", reopened.position(book.uri))
            assertEquals(book, reopened.lastBook.first())
        }
    }

    @Test
    fun `la pagina para volver se guarda aparte y se puede borrar`() = runTest {
        withRepository { repository ->
            repository.savePosition("content://libro-1", "notas")
            repository.saveReturnPosition("content://libro-1", "capítulo 1")

            assertEquals("notas", repository.position("content://libro-1"))
            assertEquals("capítulo 1", repository.returnPosition("content://libro-1"))

            repository.saveReturnPosition("content://libro-1", null)

            assertNull(repository.returnPosition("content://libro-1"))
            assertEquals("notas", repository.position("content://libro-1"))
        }
    }

    /** Abre el almacenamiento, ejecuta [block] y lo cierra, como hace la app. */
    private suspend fun TestScope.withRepository(
        block: suspend (ReadingPositionRepository) -> Unit
    ) {
        val job = Job()
        val dataStore =
            PreferenceDataStoreFactory.create(
                scope = CoroutineScope(coroutineContext + job),
                produceFile = { storageFile }
            )
        block(ReadingPositionRepository(dataStore))
        job.cancelAndJoin()
    }
}
