package app.raccoontail.catalog

import app.raccoontail.domain.CatalogSource
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.HttpResponseData

internal const val USER_AGENT = "RaccoonTail/prueba"

/** Un servidor de mentira que contesta con [answer] y recuerda lo que le pidieron. */
internal class FakeServer(
    private val answer: suspend MockRequestHandleScope.(HttpRequestData) -> HttpResponseData
) {
    private val engine = MockEngine { answer(it) }

    val client = catalogClient(engine, USER_AGENT)
    val requests: List<HttpRequestData> get() = engine.requestHistory

    fun catalog(source: CatalogSource): Catalog = catalogs(client).single { it.source == source }
}

/** Contesta siempre [body]. */
internal fun serverWith(body: String) = FakeServer { respond(body) }

/** Una respuesta real, guardada en `src/test/resources`. */
internal fun savedResponse(name: String): String =
    checkNotNull(FakeServer::class.java.getResource("/$name")) { "Falta $name" }.readText()
