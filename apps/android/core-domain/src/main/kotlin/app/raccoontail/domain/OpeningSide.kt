package app.raccoontail.domain

/** Dónde está el lomo de un libro cerrado, visto de frente. Al abrirlo, la tapa gira ahí. */
enum class OpeningSide {
    LEFT_SPINE,
    RIGHT_SPINE
}

/**
 * Depende del origen de la obra y no del idioma del archivo: una novela ligera traducida se
 * sigue abriendo como en Japón.
 */
fun openingSide(kind: SeriesKind): OpeningSide = when (kind) {
    SeriesKind.LIGHT_NOVEL, SeriesKind.MANGA -> OpeningSide.RIGHT_SPINE
    SeriesKind.OTHER -> OpeningSide.LEFT_SPINE
}
