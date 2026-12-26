package app.raccoontail.ui

import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

/** Un tomo tiene como mucho 4 cifras y puede ser intermedio, como el 4.5. */
private val VolumeText = Regex("""\d{1,4}([.,]\d{1,2})?""")

/** Cuántos tomos seguidos hacen falta para escribir "1 a 3" en vez de nombrarlos. */
private const val SHORTEST_RANGE = 3

/** Crear uno es lento y el estante escribe un número por portada: se guarda uno por idioma. */
private val volumeFormats = ConcurrentHashMap<Locale, NumberFormat>()

/** Escribe el tomo como en cada idioma: "4", "4.5" o "4,5". */
fun formatVolume(number: Double, locale: Locale): String {
    val format =
        volumeFormats.getOrPut(locale) {
            NumberFormat.getInstance(locale).apply { isGroupingUsed = false }
        }
    // Uno mismo no puede escribir dos números a la vez.
    return synchronized(format) { format.format(number) }
}

/** Entiende el tomo que escribe el usuario, con punto o con coma. `null` si no es un número. */
fun parseVolume(text: String): Double? =
    text.trim().takeIf(VolumeText::matches)?.replace(',', '.')?.toDouble()

/** Suma [step] al tomo escrito, sin bajar de 0. Si no hay ninguno, empieza en 0. */
fun moveVolume(text: String, step: Int, locale: Locale): String =
    formatVolume(((parseVolume(text) ?: 0.0) + step).coerceAtLeast(0.0), locale)

/** Vale un número o nada: hay libros sin tomo. */
fun isValidVolume(text: String): Boolean = text.isBlank() || parseVolume(text) != null

/**
 * Junta los tomos seguidos, que llegan en orden: 1, 2, 3 y 5 son "de 1 a 3" y "5". Un tomo
 * solo es un tramo que empieza y termina en él.
 */
fun volumeRanges(numbers: List<Double>): List<ClosedRange<Double>> {
    val runs = mutableListOf<MutableList<Double>>()
    for (number in numbers) {
        val run = runs.lastOrNull()
        if (run != null &&
            run.last() + 1 == number
        ) {
            run += number
        } else {
            runs += mutableListOf(number)
        }
    }
    return runs.flatMap { run ->
        if (run.size >= SHORTEST_RANGE) listOf(run.first()..run.last()) else run.map { it..it }
    }
}
