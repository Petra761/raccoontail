package app.raccoontail.data.series

import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import app.raccoontail.domain.accentColor
import app.raccoontail.domain.spineColor
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** Las portadas se guardan grandes. Para saber sus colores basta una octava parte. */
private const val SHRINK_BY = 8

private const val REMEMBERED = 50

/**
 * Los colores de una portada, como 0xRRGGBB.
 *
 * @property accent el segundo color, si lo tiene.
 */
data class CoverColors(val spine: Int, val accent: Int?)

/** Los colores de [cover], una portada ya abierta. Tarda: no se llama al dibujar. */
fun coverColors(cover: Bitmap): CoverColors {
    val colors = imageColors(cover)
    val spine = spineColor(colors)
    return CoverColors(spine, accentColor(colors, spine))
}

/** Calcula los colores de las portadas guardadas en el celular. */
@Singleton
class CoverColorsRepository @Inject constructor() {
    private val remembered = LruCache<String, CoverColors>(REMEMBERED)

    /** `null` si falta el archivo o está dañado. Recuerda las últimas. */
    suspend fun colorsOf(path: String): CoverColors? = remembered[path]
        ?: withContext(Dispatchers.Default) {
            val options = BitmapFactory.Options().apply { inSampleSize = SHRINK_BY }
            BitmapFactory.decodeFile(path, options)?.let(::coverColors)
        }?.also { remembered.put(path, it) }
}
