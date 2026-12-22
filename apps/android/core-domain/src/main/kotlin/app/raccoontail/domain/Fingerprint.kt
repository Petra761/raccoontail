package app.raccoontail.domain

import java.security.MessageDigest

/** Cuántos bytes se leen del inicio y del final de cada archivo. */
const val FINGERPRINT_BLOCK_BYTES = 65_536

/**
 * Huella de un archivo: lo reconoce aunque se mueva o se renombre.
 *
 * Tiene que dar lo mismo en el celular y en la web, así que el método no se puede cambiar
 * sin subir su versión, el `1` del principio. Está descrito paso a paso en
 * docs/arquitectura.md, sección "Carpetas y archivos".
 *
 * @param start los primeros [FINGERPRINT_BLOCK_BYTES] bytes, o todo el archivo si es más corto.
 * @param end los últimos [FINGERPRINT_BLOCK_BYTES] bytes de lo que queda después de
 *   [start], o todo ese resto si es más corto.
 */
fun fingerprint(sizeBytes: Long, start: ByteArray, end: ByteArray): String {
    val sha256 =
        MessageDigest.getInstance("SHA-256").run {
            update(start)
            digest(end)
        }
    return "1-$sizeBytes-${sha256.toHexString()}"
}
