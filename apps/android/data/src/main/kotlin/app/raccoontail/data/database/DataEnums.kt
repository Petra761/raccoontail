package app.raccoontail.data.database

// Valores fijos de las tablas. Se guardan por su nombre: cambiar uno obliga a escribir
// una migración. Los que también usa el núcleo (BookFormat, SeriesKind y ReadingStatus)
// están en core-domain.

/** Si el archivo sigue en su carpeta. */
enum class FilePresence {
    PRESENT,

    /** "Archivo no encontrado": conserva su tomo, su progreso y sus marcadores. */
    MISSING
}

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

/** En qué punto de la revisión está un archivo. */
enum class ReviewStatus {
    /** Espera conexión para consultar el catálogo. */
    PENDING_LOOKUP,

    /** Tiene una propuesta lista. */
    READY,

    /** El catálogo no encontró nada. */
    NO_MATCH,

    /** La consulta falló tras varios intentos. */
    LOOKUP_FAILED,

    /** El usuario lo dejó para después. */
    POSTPONED,

    APPROVED,

    /** Se aprobó sin conexión y el catálogo propone algo nuevo. */
    SUGGESTION,

    /** El usuario descartó esa sugerencia. */
    DISMISSED,

    /** No se puede abrir. */
    UNREADABLE,

    /** El archivo pasó a ignorados. */
    IGNORED
}

/** Por qué no se puede abrir un archivo en revisión. */
enum class UnreadableReason {
    DRM,
    DAMAGED
}

/** De dónde salió la propuesta de la revisión. */
enum class ProposalSource {
    FILE_ONLY,
    CATALOG
}

/** Catálogos en línea que consulta la app. */
enum class CatalogSource {
    ANILIST,
    MANGAUPDATES,
    OPEN_LIBRARY
}

/** Qué clase de título es cada uno de los que tiene una serie. */
enum class TitleType {
    ROMAJI,
    NATIVE,
    ENGLISH,
    SPANISH_OFFICIAL,
    SPANISH_FAN,
    FILE_NAME,
    OTHER
}

/** De dónde salió la portada de un tomo. */
enum class CoverSource {
    FILE,
    CATALOG,
    USER
}
