package app.raccoontail.catalog

import io.ktor.client.HttpClient
import io.ktor.client.engine.HttpClientEngine
import io.ktor.client.network.sockets.ConnectTimeoutException
import io.ktor.client.network.sockets.SocketTimeoutException
import io.ktor.client.plugins.HttpRequestTimeoutException
import io.ktor.client.plugins.HttpTimeout
import io.ktor.client.plugins.UserAgent
import io.ktor.client.request.HttpRequestBuilder
import io.ktor.client.request.request
import io.ktor.client.request.setBody
import io.ktor.client.statement.HttpResponse
import io.ktor.client.statement.bodyAsBytes
import io.ktor.client.statement.bodyAsText
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.content.TextContent
import io.ktor.http.isSuccess
import kotlin.time.Duration.Companion.seconds
import kotlinx.io.IOException
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

private const val CONNECT_TIMEOUT = 10_000L
private const val REQUEST_TIMEOUT = 20_000L

/** Cada catálogo manda muchos más datos de los que se usan. */
internal val catalogJson = Json { ignoreUnknownKeys = true }

/** Quien se conecta a los catálogos. [userAgent] dice qué app es y cómo contactar con ella. */
fun catalogClient(engine: HttpClientEngine, userAgent: String): HttpClient = HttpClient(engine) {
    install(UserAgent) { agent = userAgent }
    install(HttpTimeout) {
        connectTimeoutMillis = CONNECT_TIMEOUT
        requestTimeoutMillis = REQUEST_TIMEOUT
    }
}

/**
 * Descarga la imagen de una portada.
 *
 * @throws CatalogException si no se pudo.
 */
suspend fun HttpClient.downloadCover(url: String): ByteArray =
    send(url, read = { bodyAsBytes() }) { method = HttpMethod.Get }

/** Pide [url] y convierte la respuesta. Lanza [CatalogException] si algo falla. */
internal suspend inline fun <reified T> HttpClient.fetch(
    url: String,
    crossinline configure: HttpRequestBuilder.() -> Unit = {}
): T {
    val text = send(url, read = { bodyAsText() }) { configure() }
    return try {
        catalogJson.decodeFromString<T>(text)
    } catch (e: SerializationException) {
        throw CatalogException.Failed("Respuesta que no se entiende", e)
    }
}

/** Como [fetch], enviando [body]. */
internal suspend inline fun <reified T> HttpClient.fetchPosting(url: String, body: JsonObject): T =
    fetch(url) {
        method = HttpMethod.Post
        setBody(TextContent(body.toString(), ContentType.Application.Json))
    }

/** Envía la consulta y traduce cada fallo a un [CatalogException]. */
internal suspend fun <T> HttpClient.send(
    url: String,
    read: suspend HttpResponse.() -> T,
    configure: HttpRequestBuilder.() -> Unit
): T = try {
    val response = request(url, configure)
    when {
        response.status.isSuccess() -> response.read()

        response.status == HttpStatusCode.TooManyRequests ||
            response.status == HttpStatusCode.ServiceUnavailable ->
            throw CatalogException.Busy(
                response.headers[HttpHeaders.RetryAfter]?.toLongOrNull()?.seconds
            )

        else -> throw CatalogException.Failed("El catálogo respondió ${response.status}")
    }
} catch (e: IOException) {
    throw when (e) {
        // Hay internet, pero el catálogo no contesta.
        is HttpRequestTimeoutException, is ConnectTimeoutException, is SocketTimeoutException ->
            CatalogException.Failed("El catálogo no contesta", e)

        else -> CatalogException.NoConnection(e)
    }
}
