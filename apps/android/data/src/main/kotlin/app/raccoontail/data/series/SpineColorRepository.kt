package app.raccoontail.data.series

import app.raccoontail.data.database.RaccoonTailDatabase
import app.raccoontail.domain.PAPER_SPINE
import javax.inject.Inject

/**
 * Guarda el color del lomo de cada tomo, y el segundo, que salen de su portada. Se hace una sola
 * vez: así el estante no tiene que leer las portadas de los tomos que muestra de lomo.
 */
class SpineColorRepository @Inject constructor(
    database: RaccoonTailDatabase,
    private val covers: CoverColorsRepository
) {
    private val dao = database.seriesDao()

    /** Calcula los que faltan y espera a los siguientes. No termina: se cancela. */
    suspend fun fillMissing() {
        dao.observeWithoutSpineColor().collect { volumes ->
            for (volume in volumes) {
                val colors = volume.coverPath?.let { covers.colorsOf(it) }
                val spine = colors?.spine ?: PAPER_SPINE
                dao.saveSpineColor(volume.id, volume.coverPath, spine, colors?.accent)
            }
        }
    }
}
