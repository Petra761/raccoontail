package app.raccoontail.data.review

import android.content.Context
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import androidx.core.net.toUri
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import java.io.IOException
import javax.inject.Inject
import kotlin.time.Instant
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val JPEG_QUALITY = 85

// Con este tamaño se ve bien en la ficha de la serie.
private const val USER_IMAGE_WIDTH = 600
private const val USER_IMAGE_HEIGHT = 900

/** Las portadas, guardadas como imágenes en la carpeta privada de la app. */
class CoverFiles @Inject constructor(@param:ApplicationContext private val context: Context) {
    /**
     * Guarda [cover] y devuelve dónde quedó. El nombre es la huella del libro: volver a
     * importarlo no la repite.
     */
    suspend fun save(cover: Bitmap, fingerprint: String): String = withContext(Dispatchers.IO) {
        val file = file(fingerprint).apply { parentFile?.mkdirs() }
        file.outputStream().use { cover.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        file.path
    }

    /** La portada que se guardó de ese libro, o `null` si no traía. */
    suspend fun of(fingerprint: String): String? = withContext(Dispatchers.IO) {
        file(fingerprint).takeIf { it.exists() }?.path
    }

    /**
     * Guarda una copia reducida de la imagen [uri] para el tomo [volumeId]. Es `null` si no se
     * puede abrir. Cada una lleva el momento en el nombre: con el mismo, se seguiría viendo la
     * anterior, que ya está cargada.
     */
    suspend fun saveUserImage(uri: String, volumeId: Long, now: Instant): String? {
        val image = withContext(Dispatchers.IO) { decode(uri) } ?: return null
        return save(image, "${userPrefix(volumeId)}${now.toEpochMilliseconds()}")
    }

    /** Las imágenes que eligió el usuario para ese tomo, de la más antigua a la última. */
    suspend fun userImages(volumeId: Long): List<String> = withContext(Dispatchers.IO) {
        val prefix = userPrefix(volumeId)
        folder
            .listFiles { file -> file.name.startsWith(prefix) }
            .orEmpty()
            .sortedBy { it.nameWithoutExtension.removePrefix(prefix).toLongOrNull() }
            .map { it.path }
    }

    /**
     * Guarda la portada [image] de un respaldo para el tomo [volumeId] y devuelve dónde quedó.
     *
     * @param chosenAt cuándo la eligió el usuario; `null` si es la miniatura de una de la app.
     */
    suspend fun saveFromBackup(image: File, volumeId: Long, chosenAt: Instant?): String =
        withContext(Dispatchers.IO) {
            val name =
                if (chosenAt == null) {
                    "$THUMBNAIL_PREFIX$volumeId"
                } else {
                    "${userPrefix(volumeId)}${chosenAt.toEpochMilliseconds()}"
                }
            image.copyTo(file(name), overwrite = true).path
        }

    /** Cuándo eligió el usuario la imagen [path]: lo dice su nombre. */
    fun chosenAt(path: String): Instant? = File(path)
        .nameWithoutExtension
        .substringAfterLast('_')
        .toLongOrNull()
        ?.let(Instant::fromEpochMilliseconds)

    suspend fun delete(paths: List<String>) = withContext(Dispatchers.IO) {
        paths.forEach { File(it).delete() }
    }

    /** Abre la imagen ya reducida y derecha: las fotos del celular suelen guardarse giradas. */
    private fun decode(uri: String): Bitmap? = try {
        val source = ImageDecoder.createSource(context.contentResolver, uri.toUri())
        ImageDecoder.decodeBitmap(source) { decoder, info, _ ->
            val shrinkBy =
                minOf(info.size.width / USER_IMAGE_WIDTH, info.size.height / USER_IMAGE_HEIGHT)
            decoder.setTargetSampleSize(shrinkBy.coerceAtLeast(1))
            // En la memoria normal: de la de la tarjeta gráfica no se puede guardar.
            decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
        }
    } catch (_: IOException) {
        null
    } catch (_: SecurityException) {
        null
    }

    private fun userPrefix(volumeId: Long) = "user_${volumeId}_"

    private val folder get() = File(context.filesDir, "covers")

    private fun file(fingerprint: String) = File(folder, "${fingerprint.replace('/', '_')}.jpg")

    companion object {
        /** Empieza así el nombre de las portadas reducidas que trae un respaldo. */
        const val THUMBNAIL_PREFIX = "miniature_"
    }
}
