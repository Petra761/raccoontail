package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Test

class FingerprintTest {
    // Valores fijos: la web tiene que obtener exactamente los mismos.
    @Test
    fun `la huella de un archivo corto`() {
        assertEquals(
            "1-4-b221d9dbb083a7f33428d7c2a3c3198ae925614d70210e28716ccaa7cd4ddb79",
            fingerprint(sizeBytes = 4, start = "hola".encodeToByteArray(), end = byteArrayOf())
        )
    }

    @Test
    fun `la huella de un archivo vacio`() {
        assertEquals(
            "1-0-e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855",
            fingerprint(sizeBytes = 0, start = byteArrayOf(), end = byteArrayOf())
        )
    }

    @Test
    fun `cambia si cambia el inicio, el final o el tamano`() {
        val original = fingerprint(200_000, start = byteArrayOf(1), end = byteArrayOf(2))

        assertNotEquals(original, fingerprint(200_000, byteArrayOf(9), byteArrayOf(2)))
        assertNotEquals(original, fingerprint(200_000, byteArrayOf(1), byteArrayOf(9)))
        assertNotEquals(original, fingerprint(200_001, byteArrayOf(1), byteArrayOf(2)))
    }
}
