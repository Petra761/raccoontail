package app.raccoontail.domain

/** Tipo de obra. */
enum class SeriesKind {
    LIGHT_NOVEL,
    MANGA,
    OTHER
}

/**
 * Una obra en un formato: la light novel y el manga de una misma obra son dos series.
 *
 * @property primaryTitle título en japonés romanizado, o el original si no es japonesa.
 * @property volumes los tomos que el usuario tiene, en cualquier orden.
 */
data class Series(
    val id: Long,
    val kind: SeriesKind,
    val primaryTitle: String,
    val volumes: List<Volume>
) {
    /** Los tomos en orden de lectura. Los que no tienen número van al final. */
    val orderedVolumes: List<Volume>
        get() = volumes.sortedWith(compareBy(nullsLast()) { it.number })

    /**
     * Es un libro que no pertenece a ninguna serie: por dentro, una serie con un solo
     * tomo sin número. Con número es una serie de la que solo se tiene ese tomo.
     */
    val isStandalone: Boolean
        get() = volumes.size == 1 && volumes.single().number == null

    /** El tomo que se lee después de [volume], o `null` si el usuario no lo tiene. */
    fun volumeAfter(volume: Volume): Volume? {
        val number = volume.number ?: return null
        return orderedVolumes.firstOrNull { it.number != null && it.number > number }
    }
}
