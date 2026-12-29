package app.raccoontail.reader

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.graphics.ImageDecoder
import app.raccoontail.data.series.imageColors
import app.raccoontail.domain.CoverColor
import app.raccoontail.domain.DARK_SPINE
import app.raccoontail.domain.PAPER_SPINE
import app.raccoontail.domain.contrast
import app.raccoontail.domain.mix
import app.raccoontail.domain.spineColor
import java.io.IOException
import java.nio.ByteBuffer
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url
import org.readium.r2.shared.util.data.asInputStream
import org.readium.r2.shared.util.getOrElse
import org.readium.r2.shared.util.use

/** Lado corto desde el que una imagen es una ilustración y no un adorno o un separador. */
private const val SMALLEST_SIDE = 200

/** Se puede ampliar sin que se vea borrosa y cabe en la memoria. Las hay de 6000 por 8400. */
private const val LONGEST_SIDE = 4096

/** Para saber los colores de una imagen basta con una muy reducida. */
private const val SIDE_FOR_COLORS = 128

/** Fondo del visor con las que están en blanco y negro. */
private const val NEUTRAL_BACKGROUND = 0x14161C

/** Contraste del blanco con el fondo del visor: lo deja casi negro. */
private const val VIEWER_CONTRAST = 15.0

/** @property description lo que dice el libro de ella, si dice algo. */
internal data class Illustration(
    val href: Url,
    val description: String?,
    val width: Int,
    val height: Int
) {
    val isWide: Boolean get() = width > height
}

/** Las ilustraciones del libro, en el orden en que salen y sin repetir. */
internal suspend fun Publication.illustrations(): List<Illustration> = withContext(Dispatchers.IO) {
    readingOrder
        .flatMap { link -> imagesIn(link.url().removeFragment()) }
        .distinctBy { (href, _) -> href }
        .mapNotNull { (href, description) ->
            val (width, height) = imageSize(href) ?: return@mapNotNull null
            Illustration(href, description, width, height)
                .takeIf { minOf(width, height) >= SMALLEST_SIDE }
        }
}

/** Qué lugar ocupa entre las ilustraciones la de [image], o `null` si no es una de ellas. */
internal fun List<Illustration>.positionOf(image: Url?): Int? =
    image?.let { indexOfFirst { it.href.isEquivalent(image) } }?.takeIf { it >= 0 }

/** Dirección y descripción de cada imagen de [file], un archivo interno del libro. */
private suspend fun Publication.imagesIn(file: Url): List<Pair<Url, String?>> {
    val bytes = get(file)?.use { it.read().getOrElse { null } } ?: return emptyList()
    return Jsoup.parse(bytes.decodeToString()).select("img, svg image").mapNotNull { image ->
        val source = image.imageSource() ?: return@mapNotNull null
        file.resolve(source).normalize() to image.attr("alt").ifBlank { null }
    }
}

/** La dirección de una etiqueta `img`, o de una `image` de las que van dentro de un `svg`. */
internal fun Element.imageSource(): Url? = listOf("src", "xlink:href", "href")
    .firstNotNullOfOrNull { name -> attr(name).ifBlank { null } }
    // Hay libros con espacios, tildes o japonés tal cual en la dirección.
    ?.let { Url(it) ?: Url.fromDecodedPath(it) }

/** Ancho y alto, leyendo solo el principio del archivo. `null` si no es una imagen. */
private suspend fun Publication.imageSize(href: Url): Pair<Int, Int>? {
    val options = BitmapFactory.Options().apply { inJustDecodeBounds = true }
    get(href)?.use { resource ->
        try {
            resource.asInputStream().use { BitmapFactory.decodeStream(it, null, options) }
        } catch (_: IOException) {
            // Un archivo dañado queda sin medidas.
        }
    }
    return (options.outWidth to options.outHeight)
        .takeIf { (width, height) -> width > 0 && height > 0 }
}

/** La imagen lista para verla. Es `null` si no se puede abrir. */
internal suspend fun Publication.loadIllustration(href: Url): Bitmap? =
    // Como la guarda la tarjeta gráfica: no ocupa además la memoria de la app.
    decode(href, LONGEST_SIDE, ImageDecoder.ALLOCATOR_DEFAULT)?.apply {
        // Android guarda versiones reducidas: la imagen entera se ve sin dientes de sierra.
        setHasMipMap(true)
    }

/** Los colores más presentes de la imagen. Ninguno si no se puede abrir. */
internal suspend fun Publication.illustrationColors(href: Url): List<CoverColor> =
    decode(href, SIDE_FOR_COLORS, ImageDecoder.ALLOCATOR_SOFTWARE)?.let(::imageColors).orEmpty()

/** Con el lado largo de [longestSide] puntos como mucho. No cambia los colores. */
private suspend fun Publication.decode(href: Url, longestSide: Int, allocator: Int): Bitmap? =
    withContext(Dispatchers.IO) {
        val bytes =
            get(href)?.use { it.read().getOrElse { null } } ?: return@withContext null
        try {
            val source = ImageDecoder.createSource(ByteBuffer.wrap(bytes))
            ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
                decoder.allocator = allocator
                val longest = maxOf(info.size.width, info.size.height)
                if (longest > longestSide) {
                    fun reduced(side: Int) = (side * longestSide / longest).coerceAtLeast(1)
                    decoder.setTargetSize(reduced(info.size.width), reduced(info.size.height))
                }
            }
        } catch (_: IOException) {
            null
        }
    }

/** Un tono casi negro de la propia imagen, para que nada compita con ella. */
internal fun viewerBackground(colors: List<CoverColor>): Int {
    val main = spineColor(colors)
    if (main == PAPER_SPINE || main == DARK_SPINE) return NEUTRAL_BACKGROUND
    return (100 downTo 0)
        .map { part -> mix(main, 0x000000, part / 100.0) }
        .first { contrast(0xFFFFFF, it) >= VIEWER_CONTRAST }
}
