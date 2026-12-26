package app.raccoontail.domain

/** Estado de lectura de un tomo. El orden importa: van de menos a más leído. */
enum class ReadingStatus {
    PENDING,
    READING,
    FINISHED
}

/**
 * Estado que queda cuando la app lo cambia sola: avanza a [next], pero nunca retrocede.
 * Así, abrir un tomo terminado no lo vuelve a poner en lectura.
 */
fun ReadingStatus.advancedTo(next: ReadingStatus): ReadingStatus = maxOf(this, next)
