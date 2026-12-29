package app.raccoontail.data.series

import android.graphics.Bitmap
import androidx.palette.graphics.Palette
import app.raccoontail.domain.CoverColor

/** En cuántos colores se resume una imagen. */
private const val COLOR_COUNT = 16

/** Los colores más presentes de [image], una portada o una ilustración. */
fun imageColors(image: Bitmap): List<CoverColor> = Palette
    .from(image)
    .maximumColorCount(COLOR_COUNT)
    // Sus filtros quitan los tonos de piel, que aquí también cuentan.
    .clearFilters()
    .generate()
    .swatches
    // Sin la transparencia, que ocupa los 8 bits más altos.
    .map { CoverColor(it.rgb and 0xFFFFFF, it.population) }
