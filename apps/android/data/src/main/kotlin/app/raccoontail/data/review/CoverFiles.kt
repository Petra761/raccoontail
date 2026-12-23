package app.raccoontail.data.review

import android.content.Context
import android.graphics.Bitmap
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

private const val JPEG_QUALITY = 85

/** Las portadas, guardadas como imágenes en la carpeta privada de la app. */
class CoverFiles @Inject constructor(@param:ApplicationContext private val context: Context) {
    /**
     * Guarda [cover] y devuelve dónde quedó. El nombre es la huella del libro: volver a
     * importarlo no la repite.
     */
    suspend fun save(cover: Bitmap, fingerprint: String): String = withContext(Dispatchers.IO) {
        val folder = File(context.filesDir, "covers").apply { mkdirs() }
        val file = File(folder, "${fingerprint.replace('/', '_')}.jpg")
        file.outputStream().use { cover.compress(Bitmap.CompressFormat.JPEG, JPEG_QUALITY, it) }
        file.path
    }
}
