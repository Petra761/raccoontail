package app.raccoontail.identify

import app.raccoontail.data.catalog.CoverChoice
import app.raccoontail.data.catalog.SavedWork
import app.raccoontail.data.series.CoverColors

/**
 * Lo que se sabe de la obra elegida. Llega por partes: primero lo que ya está en el celular.
 *
 * @property chosen la obra, con los datos que ya se tenían.
 * @property details es `null` mientras se traen los datos de la obra.
 * @property ownColors los de la primera portada de [ownCovers].
 */
data class IdentifyDetailsState(
    val subject: IdentifySubject? = null,
    val chosen: SavedWork? = null,
    val details: IdentifyDetails? = null,
    val ownColors: CoverColors? = null,
    val catalogColors: CoverColors? = null
) {
    /** Las portadas que ya tienen los libros. Las del catálogo que se les propusieron no cuentan. */
    val ownCovers: List<SubjectCover>
        get() {
            val covers = subject?.covers.orEmpty()
            val shown =
                if (details?.isSingleFile == true) {
                    covers.map { it.copy(path = details.fileCover) }
                } else {
                    covers
                }
            return shown.filter { it.path != null }
        }

    /** Si se ve la portada del catálogo o, mientras llega, su sitio. */
    val showsCatalogCover: Boolean
        get() =
            when {
                details != null -> details.saved.coverPath != null
                chosen != null -> chosen.coverPath != null || chosen.work.coverUrl != null
                else -> true
            }

    /** Se elige entre la del archivo y la del catálogo. */
    val hasCoverChoice: Boolean
        get() = details?.fileCover != null && details.saved.coverPath != null

    /** Los colores de la pantalla: los de la portada elegida o, si no se elige, la que haya. */
    fun colors(cover: CoverChoice?): CoverColors? = when {
        hasCoverChoice && cover == CoverChoice.CATALOG -> catalogColors
        ownCovers.isNotEmpty() -> ownColors
        else -> catalogColors
    }
}
