package app.raccoontail.main

/**
 * Lo que muestra la pantalla principal.
 *
 * @property pendingReviewCount libros nuevos por revisar. Con 0 no hay aviso.
 * @property continueReading series en curso. Vacía, la sección no se muestra.
 * @property shelf todas las series del estante.
 */
data class MainUiState(
    val pendingReviewCount: Int,
    val continueReading: List<ReadingSeries>,
    val shelf: List<ShelfSeries>
)

/**
 * Una serie en curso, para su tarjeta de "Continúa leyendo".
 *
 * @property progress parte leída del tomo, de 0 a 1.
 */
data class ReadingSeries(
    val seriesId: Long,
    val title: String,
    val volumeNumber: Int,
    val progress: Float
)

/** Una serie del estante. */
data class ShelfSeries(val seriesId: Long, val title: String)
