package app.raccoontail.domain

import java.text.NumberFormat
import java.util.Locale
import java.util.concurrent.ConcurrentHashMap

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
