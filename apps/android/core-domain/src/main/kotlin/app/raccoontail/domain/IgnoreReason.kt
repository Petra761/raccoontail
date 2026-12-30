package app.raccoontail.domain

/** Por qué un archivo no vuelve a la lista de revisión. */
enum class IgnoreReason {
    /** Copia exacta de otro archivo. */
    DUPLICATE,

    /** Otro archivo ocupó su lugar en el tomo. */
    REPLACED,

    /** Se quitó su serie de la biblioteca. */
    REMOVED_FROM_LIBRARY,

    /** Tiene protección anticopia o está dañado. */
    UNREADABLE
}
