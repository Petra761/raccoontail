package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.SeriesKind
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import java.io.IOException
import kotlin.time.Duration.Companion.seconds
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitAll
import kotlinx.coroutines.test.currentTime
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.testTimeSource
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class CatalogErrorsTest {
    @Test
    fun `un 429 avisa cuanto hay que esperar`() = runTest {
        val limited = FakeServer {
            respond("", HttpStatusCode.TooManyRequests, headersOf(HttpHeaders.RetryAfter, "30"))
        }
        val busy = FakeServer { respond("", HttpStatusCode.ServiceUnavailable) }

        for (source in CatalogSource.entries) {
            assertEquals(30.seconds, (errorOf(limited, source) as CatalogException.Busy).retryAfter)
            assertNull((errorOf(busy, source) as CatalogException.Busy).retryAfter)
        }
    }

    @Test
    fun `una respuesta que no se entiende es un fallo`() = runTest {
        val answers = listOf("<html>Entra en la wifi del hotel</html>", "[]", "{}", "")
        for (source in CatalogSource.entries) {
            for (answer in answers) {
                val error = errorOf(serverWith(answer), source)
                assertTrue("$source con '$answer': $error", error is CatalogException.Failed)
            }
            val broken = FakeServer { respond("{}", HttpStatusCode.InternalServerError) }
            assertTrue(errorOf(broken, source) is CatalogException.Failed)
        }
    }

    @Test
    fun `sin red se distingue de un catalogo caido`() = runTest {
        val noNetwork = FakeServer { throw IOException("sin red") }

        for (source in CatalogSource.entries) {
            assertTrue(errorOf(noNetwork, source) is CatalogException.NoConnection)
        }
    }

    @Test
    fun `la app se identifica en cada consulta`() = runTest {
        val server = serverWith("")

        for (source in CatalogSource.entries) errorOf(server, source)

        assertEquals(
            List(CatalogSource.entries.size) { USER_AGENT },
            server.requests.map { it.headers[HttpHeaders.UserAgent] }
        )
    }

    @Test
    fun `descarga una portada`() = runTest {
        val image = byteArrayOf(1, 2, 3)

        val downloaded = FakeServer { respond(image) }.client.downloadCover("https://x/a.jpg")

        assertArrayEquals(image, downloaded)
    }

    @Test
    fun `entre dos consultas pasa el tiempo acordado`() = runTest {
        val pacer = RequestPacer(2.seconds, testTimeSource)

        val startedAt = List(3) { async { pacer.run { currentTime } } }.awaitAll()

        assertEquals(listOf(0L, 2_000L, 4_000L), startedAt)
    }

    @Test
    fun `una consulta que falla no bloquea la siguiente`() = runTest {
        val pacer = RequestPacer(2.seconds, testTimeSource)

        val failure = runCatching { pacer.run { error("fallo") } }

        assertTrue(failure.isFailure)
        assertEquals(2_000L, pacer.run { currentTime })
    }

    private suspend fun errorOf(server: FakeServer, source: CatalogSource): Throwable? {
        val kind =
            if (source == CatalogSource.OPEN_LIBRARY) SeriesKind.OTHER else SeriesKind.LIGHT_NOVEL
        return runCatching { server.catalog(source).search("Overlord", kind) }.exceptionOrNull()
    }
}
