package app.raccoontail.domain

import kotlin.time.Instant

/** Formato del archivo de un libro. Por ahora la app solo abre EPUB. */
enum class BookFormat {
    EPUB,
    PDF,
    CBZ
}

/**
 * Un tomo, tal como se ve en el estante.
 *
 * @property number número de tomo; admite tomos como 1.5. Es `null` si no se conoce o
 *   si el libro no pertenece a ninguna serie.
 * @property title título propio del tomo, si lo tiene.
 * @property lastReadAt última vez que se leyó. Es `null` si nunca se abrió.
 */
data class Volume(
    val id: Long,
    val number: Double?,
    val title: String?,
    val status: ReadingStatus,
    val lastReadAt: Instant?
)
