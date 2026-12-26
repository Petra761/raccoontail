package app.raccoontail.data.book

import android.content.Context
import android.net.Uri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.publication.services.isRestricted
import org.readium.r2.shared.publication.services.positionsByReadingOrder
import org.readium.r2.shared.util.asset.AssetRetriever
import org.readium.r2.shared.util.data.ReadError
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.http.DefaultHttpClient
import org.readium.r2.shared.util.toAbsoluteUrl
import org.readium.r2.streamer.PublicationOpener
import org.readium.r2.streamer.parser.DefaultPublicationParser

/** Por qué no se pudo abrir un libro. */
enum class OpenBookError {
    /** El archivo se movió, se borró o la app ya no tiene permiso para leerlo. */
    UNREADABLE,

    /** No es un EPUB o está dañado. */
    UNSUPPORTED,

    /** Tiene protección anticopia (DRM). */
    PROTECTED
}

sealed interface OpenBookResult {
    /** [publication] es el libro ya abierto. Hay que cerrarlo al terminar. */
    data class Opened(val publication: Publication) : OpenBookResult

    data class Failed(val error: OpenBookError) : OpenBookResult
}

/** Abre archivos EPUB con Readium. */
class BookOpener @Inject constructor(@param:ApplicationContext private val context: Context) {
    /** Abre el libro para leerlo. */
    suspend fun open(uri: Uri): OpenBookResult = withContext(Dispatchers.IO) {
        openWithoutPages(uri).also { result ->
            // El lector de Readium necesita estas posiciones y, si no están listas, las
            // calcula congelando la pantalla. Aquí se calculan en segundo plano y
            // quedan guardadas dentro de publication.
            if (result is OpenBookResult.Opened) result.publication.positionsByReadingOrder()
        }
    }

    /**
     * Abre el libro solo para consultar sus datos y su portada. Es más rápido que [open]:
     * no calcula las páginas.
     */
    suspend fun openWithoutPages(uri: Uri): OpenBookResult = withContext(Dispatchers.IO) {
        val url =
            uri.toAbsoluteUrl()
                ?: return@withContext OpenBookResult.Failed(OpenBookError.UNREADABLE)

        if (!canRead(uri)) {
            return@withContext OpenBookResult.Failed(OpenBookError.UNREADABLE)
        }

        // Readium pide un cliente de internet aunque el libro sea local. No llega
        // a conectarse: la app no tiene permiso de internet.
        val httpClient = DefaultHttpClient()
        val assetRetriever = AssetRetriever(context.contentResolver, httpClient)

        // Paso 1: leer el archivo y reconocer su formato.
        val asset =
            assetRetriever.retrieve(url).getOrElse { error ->
                return@withContext OpenBookResult.Failed(error.toOpenBookError())
            }

        // Paso 2: interpretarlo como libro. Sin lector de PDF: llega en la versión 2.
        val parser =
            DefaultPublicationParser(context, httpClient, assetRetriever, pdfFactory = null)
        val publication =
            PublicationOpener(parser).open(asset, allowUserInteraction = false).getOrElse { error ->
                asset.close()
                return@withContext OpenBookResult.Failed(error.toOpenBookError())
            }

        val error =
            when {
                publication.isRestricted -> OpenBookError.PROTECTED
                !publication.conformsTo(Publication.Profile.EPUB) -> OpenBookError.UNSUPPORTED
                publication.readingOrder.isEmpty() -> OpenBookError.UNSUPPORTED
                else -> null
            }
        if (error != null) {
            publication.close()
            return@withContext OpenBookResult.Failed(error)
        }

        OpenBookResult.Opened(publication)
    }

    /**
     * Comprueba que el archivo sigue ahí y que la app aún tiene permiso. Readium 3.4.0
     * no captura estos dos errores: sin esta comprobación, la app se cerraría.
     */
    private fun canRead(uri: Uri): Boolean = try {
        context.contentResolver.openInputStream(uri)?.use { true } ?: false
    } catch (_: IOException) {
        false
    } catch (_: SecurityException) {
        false
    }

    private fun AssetRetriever.RetrieveUrlError.toOpenBookError(): OpenBookError = when (this) {
        is AssetRetriever.RetrieveUrlError.FormatNotSupported -> OpenBookError.UNSUPPORTED
        is AssetRetriever.RetrieveUrlError.SchemeNotSupported -> OpenBookError.UNREADABLE
        is AssetRetriever.RetrieveUrlError.Reading -> cause.toOpenBookError()
    }

    private fun PublicationOpener.OpenError.toOpenBookError(): OpenBookError = when (this) {
        is PublicationOpener.OpenError.FormatNotSupported -> OpenBookError.UNSUPPORTED
        is PublicationOpener.OpenError.Reading -> cause.toOpenBookError()
    }

    /** Decoding: el archivo se leyó, pero su contenido está dañado o no es un EPUB. */
    private fun ReadError.toOpenBookError(): OpenBookError =
        if (this is ReadError.Decoding) OpenBookError.UNSUPPORTED else OpenBookError.UNREADABLE
}
