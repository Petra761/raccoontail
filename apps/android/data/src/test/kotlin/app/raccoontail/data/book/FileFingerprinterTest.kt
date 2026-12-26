package app.raccoontail.data.book

import android.net.Uri
import app.raccoontail.domain.FINGERPRINT_BLOCK_BYTES
import app.raccoontail.domain.fingerprint
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment

private const val BLOCK = FINGERPRINT_BLOCK_BYTES

@RunWith(RobolectricTestRunner::class)
class FileFingerprinterTest {
    @get:Rule
    val temporary = TemporaryFolder()

    private val fingerprinter = FileFingerprinter(RuntimeEnvironment.getApplication())

    @Test
    fun `la huella de un archivo grande usa solo el inicio y el final`() = runBlocking {
        val content = ByteArray(300_000) { (it % 251).toByte() }
        val expected =
            fingerprint(
                sizeBytes = 300_000,
                start = content.copyOfRange(0, BLOCK),
                end = content.copyOfRange(300_000 - BLOCK, 300_000)
            )

        assertEquals(expected, fingerprintOf(content))
    }

    @Test
    fun `en un archivo mediano el inicio y el final no se repiten`() = runBlocking {
        val content = ByteArray(BLOCK + 10) { (it % 251).toByte() }
        val expected =
            fingerprint(
                sizeBytes = content.size.toLong(),
                start = content.copyOfRange(0, BLOCK),
                end = content.copyOfRange(BLOCK, content.size)
            )

        assertEquals(expected, fingerprintOf(content))
    }

    @Test
    fun `un archivo corto se lee entero`() = runBlocking {
        assertEquals(
            "1-4-b221d9dbb083a7f33428d7c2a3c3198ae925614d70210e28716ccaa7cd4ddb79",
            fingerprintOf("hola".encodeToByteArray())
        )
    }

    @Test
    fun `un archivo borrado o a medio copiar no tiene huella`() = runBlocking {
        assertNull(fingerprinter.fingerprint(uriOf(File(temporary.root, "no-existe.epub"))))

        val growing = temporary.newFile().apply { writeText("hola") }
        assertNull(fingerprinter.fingerprint(uriOf(growing), expectedSize = 3))
    }

    private suspend fun fingerprintOf(content: ByteArray): String? {
        val file = temporary.newFile().apply { writeBytes(content) }
        return fingerprinter.fingerprint(uriOf(file), content.size.toLong())
    }

    private fun uriOf(file: File) = Uri.fromFile(file).toString()
}
