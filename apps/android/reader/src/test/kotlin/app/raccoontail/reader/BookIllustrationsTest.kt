package app.raccoontail.reader

import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import app.raccoontail.data.book.BookOpener
import app.raccoontail.data.book.OpenBookResult
import app.raccoontail.data.book.testChapter
import app.raccoontail.data.book.writeTestEpub
import app.raccoontail.domain.CoverColor
import app.raccoontail.domain.contrast
import java.io.ByteArrayOutputStream
import java.io.File
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import org.junit.runner.RunWith
import org.readium.r2.shared.publication.Publication
import org.readium.r2.shared.util.Url
import org.robolectric.RobolectricTestRunner
import org.robolectric.RuntimeEnvironment
import org.robolectric.annotation.GraphicsMode

@GraphicsMode(GraphicsMode.Mode.NATIVE)
@RunWith(RobolectricTestRunner::class)
class BookIllustrationsTest {
    @get:Rule
    val folder = TemporaryFolder()

    @Test
    fun `salen en el orden del libro y sin repetir`() {
        val book =
            book(
                "cap1.xhtml" to
                    testChapter(
                        """<img src="img/b.png" alt="En la playa"/><img src="img/a.png"/>"""
                    ),
                "cap2.xhtml" to
                    testChapter(
                        """<p>Otra vez: <img src="./img/b.png"/><img src="img/c.png"/></p>"""
                    ),
                "img/a.png" to image(300, 400),
                "img/b.png" to image(500, 250),
                "img/c.png" to image(200, 200)
            )

        val found = runBlocking { book.illustrations() }

        assertEquals(
            listOf(
                Illustration(Url("img/b.png")!!, "En la playa", 500, 250),
                Illustration(Url("img/a.png")!!, null, 300, 400),
                Illustration(Url("img/c.png")!!, null, 200, 200)
            ),
            found
        )
        assertEquals(listOf(true, false, false), found.map { it.isWide })
    }

    @Test
    fun `cuentan las que van dentro de un dibujo svg`() {
        val book =
            book(
                "cap1.xhtml" to
                    testChapter(
                        """<svg xmlns="http://www.w3.org/2000/svg" viewBox="0 0 300 400">
                        <image width="300" height="400" xlink:href="img/a.png"/></svg>"""
                    ),
                "cap2.xhtml" to testChapter("""<svg><image href="img/b.png"/></svg>"""),
                "img/a.png" to image(300, 400),
                "img/b.png" to image(300, 400)
            )

        val found = runBlocking { book.illustrations() }

        assertEquals(listOf("img/a.png", "img/b.png"), found.map { it.href.toString() })
    }

    @Test
    fun `los adornos y las imagenes danadas quedan fuera sin romper la lista`() {
        val book =
            book(
                "cap1.xhtml" to
                    testChapter(
                        """<img src="img/separador.png"/><img src="img/rota.png"/>
                        <img src="img/no-existe.png"/><img src=""/><img src="img/buena.png"/>"""
                    ),
                "img/separador.png" to image(900, 199),
                "img/rota.png" to "esto no es una imagen".toByteArray(),
                "img/buena.png" to image(200, 300)
            )

        val found = runBlocking { book.illustrations() }

        assertEquals(listOf("img/buena.png"), found.map { it.href.toString() })
    }

    @Test
    fun `cuentan las que tienen espacios y tildes en el nombre`() {
        val book =
            book(
                "cap1.xhtml" to
                    testChapter(
                        """<img src="img/ilustración 1.png"/><img src="img/挿絵.png"/>
                        <img src="img/otra%202.png"/>"""
                    ),
                "img/ilustración 1.png" to image(300, 400),
                "img/挿絵.png" to image(300, 400),
                "img/otra 2.png" to image(300, 400)
            )

        val found = runBlocking { book.illustrations() }

        assertEquals(3, found.size)
        // En la página se toca con la dirección ya escrita de la otra forma.
        assertEquals(0, found.positionOf(Url("img/ilustraci%c3%b3n%201.png")))
        assertNull(found.positionOf(Url("img/no-existe.png")))
    }

    @Test
    fun `un libro sin ilustraciones da una lista vacia`() {
        assertEquals(emptyList<Illustration>(), runBlocking { book().illustrations() })
    }

    @Test
    fun `una enorme se reduce sin cambiarle el color`() {
        val color = Color.rgb(184, 67, 106)
        // Proporción de las más grandes de una novela real: 5953 por 8419.
        val book = book("img/a.png" to image(5953, 8419, color))

        val bitmap = runBlocking { book.loadIllustration(Url("img/a.png")!!) }

        assertNotNull(bitmap)
        assertEquals(4096, bitmap!!.height)
        assertEquals(2896, bitmap.width)
        val pixel = bitmap.copy(Bitmap.Config.ARGB_8888, false).getPixel(1000, 2000)
        assertEquals(color, pixel)
    }

    @Test
    fun `una pequena no se agranda`() {
        val book = book("img/a.png" to image(300, 400))

        val bitmap = runBlocking { book.loadIllustration(Url("img/a.png")!!) }

        assertEquals(300 to 400, bitmap!!.width to bitmap.height)
    }

    @Test
    fun `una danada no se abre`() {
        val whole = image(300, 400)
        val book = book("rota.png" to "nada".toByteArray(), "cortada.png" to whole.copyOf(40))

        assertNull(runBlocking { book.loadIllustration(Url("rota.png")!!) })
        assertNull(runBlocking { book.loadIllustration(Url("cortada.png")!!) })
        assertNull(runBlocking { book.loadIllustration(Url("no-existe.png")!!) })
    }

    @Test
    fun `el fondo sale de la imagen y el blanco se lee encima`() {
        val colors = listOf(0xF4B942, 0xB8436A, 0xFFFFFF, 0x000000, 0x00FF00, 0x8FB6E8)

        for (color in colors) {
            val background = viewerBackground(listOf(CoverColor(color, 100)))
            assertTrue(contrast(0xFFFFFF, background) >= 4.5)
        }
        assertTrue(contrast(0xFFFFFF, viewerBackground(emptyList())) >= 4.5)

        // Una imagen azul da un fondo azulado, no uno negro.
        val blue = viewerBackground(listOf(CoverColor(0x2E77B8, 100)))
        assertTrue((blue and 0xFF) > (blue shr 16))
        assertFalse(blue == 0)
    }

    private fun book(vararg files: Pair<String, ByteArray>): Publication {
        val file = File(folder.root, "libro.epub")
        writeTestEpub(file, replacing = mapOf(*files))
        val opened =
            runBlocking {
                BookOpener(RuntimeEnvironment.getApplication()).open(Uri.fromFile(file))
            }
        return (opened as OpenBookResult.Opened).publication
    }

    private fun image(width: Int, height: Int, color: Int = Color.BLUE): ByteArray {
        val bitmap = Bitmap.createBitmap(width, height, Bitmap.Config.ARGB_8888)
        bitmap.eraseColor(color)
        val file = ByteArrayOutputStream()
        bitmap.compress(Bitmap.CompressFormat.PNG, 100, file)
        return file.toByteArray()
    }
}
