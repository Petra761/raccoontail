package app.raccoontail.data.book

import android.content.Context
import android.os.ParcelFileDescriptor
import androidx.core.net.toUri
import app.raccoontail.domain.FINGERPRINT_BLOCK_BYTES
import app.raccoontail.domain.fingerprint
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.FileInputStream
import java.io.IOException
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Calcula la huella de un archivo leyendo solo su inicio y su final. */
class FileFingerprinter @Inject constructor(
    @param:ApplicationContext private val context: Context
) {
    /**
     * Huella del archivo [uri], o `null` si no se puede leer.
     *
     * @param expectedSize tamaño que dio Android al listarlo. Si ya no coincide, el archivo
     *   se está copiando: se deja para la próxima revisión.
     */
    suspend fun fingerprint(uri: String, expectedSize: Long? = null): String? =
        withContext(Dispatchers.IO) {
            try {
                context.contentResolver.openFileDescriptor(uri.toUri(), "r")?.use { file ->
                    // Es -1 si el archivo solo se puede leer de corrido, sin saltar al final.
                    val size = file.statSize
                    val readable = size >= 0 && (expectedSize == null || size == expectedSize)
                    if (readable) file.fingerprint(size) else null
                }
            } catch (_: IOException) {
                null
            } catch (_: RuntimeException) {
                // Sin permiso es una SecurityException; cada app de archivos tiene las suyas.
                null
            }
        }

    private fun ParcelFileDescriptor.fingerprint(size: Long): String? {
        val startSize = minOf(size, FINGERPRINT_BLOCK_BYTES.toLong())
        val endSize = minOf(size - startSize, FINGERPRINT_BLOCK_BYTES.toLong())
        FileInputStream(fileDescriptor).use { input ->
            val start = input.readNBytes(startSize.toInt())
            // Salta el centro sin leerlo.
            input.channel.position(size - endSize)
            val end = input.readNBytes(endSize.toInt())
            val complete = start.size + end.size.toLong() == startSize + endSize
            return if (complete) fingerprint(size, start, end) else null
        }
    }
}
