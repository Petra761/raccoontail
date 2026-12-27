package app.raccoontail.data.series

import android.graphics.BitmapFactory
import androidx.palette.graphics.Palette
import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.domain.CoverColor
import app.raccoontail.domain.accentColor
import app.raccoontail.domain.spineColor
import javax.inject.Inject
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/** En cuántos colores se resume una portada. */
private const val COLOR_COUNT = 16

/** Las portadas se guardan grandes. Para saber sus colores basta una octava parte. */
private const val SHRINK_BY = 8

/**
 * Calcula el color del lomo de cada tomo, y el segundo, a partir de su portada. Se hace una sola vez y se
 * guarda: así el estante no tiene que leer las portadas de los tomos que muestra de lomo.
 */
class SpineColorRepository @Inject constructor(database: RaccoonTailDatabase) {
    private val dao = database.seriesDao()

    /** Calcula los que faltan y espera a los siguientes. No termina: se cancela. */
    suspend fun fillMissing() {
        dao.observeWithoutSpineColor().collect { volumes ->
            for (volume in volumes) {
                val colors = volume.coverPath?.let { colorsOf(it) }.orEmpty()
                val spine = spineColor(colors)
                dao.saveSpineColor(volume.id, volume.coverPath, spine, accentColor(colors, spine))
            }
        }
    }

    /** Los colores de la portada. Si falta el archivo o está dañado, ninguno. */
    private suspend fun colorsOf(path: String): List<CoverColor> =
        withContext(Dispatchers.Default) {
            val options = BitmapFactory.Options().apply { inSampleSize = SHRINK_BY }
            val cover =
                BitmapFactory.decodeFile(path, options) ?: return@withContext emptyList()
            Palette
                .from(cover)
                .maximumColorCount(COLOR_COUNT)
                // Sus filtros quitan los tonos de piel, que aquí también cuentan.
                .clearFilters()
                .generate()
                .swatches
                // Sin la transparencia, que ocupa los 8 bits más altos.
                .map { CoverColor(it.rgb and 0xFFFFFF, it.population) }
        }
}
