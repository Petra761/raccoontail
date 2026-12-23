package app.raccoontail.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class BookRecognitionTest {
    // Los cinco primeros repiten los datos de EPUB reales del usuario.

    @Test
    fun `la serie interna manda sobre el nombre del archivo`() {
        val book =
            recognize(
                fileName = "01 ¡Demasiadas Heroína Perdedoras!.epub",
                title = "Too Many Losing Heroines! - Volumen 01 [Vlady]",
                series = "Too Many Losing Heroines! [NL]",
                volumeNumber = 1.0
            )

        assertEquals("Too Many Losing Heroines!", book.title)
        assertEquals(1.0, book.volumeNumber)
        assertEquals(SeriesKind.LIGHT_NOVEL, book.kind)
        assertFalse(book.needsCheck)
        assertEquals(
            listOf(KnownTitle("¡Demasiadas Heroína Perdedoras!", isFileName = true)),
            book.otherTitles
        )
    }

    @Test
    fun `guarda tambien el titulo interno si es otro`() {
        val book =
            recognize(
                fileName = "Makiene-V02-Vlady.epub",
                title = "Make Heroine ga Oosugiru! - Volumen 02 [Vlady]",
                series = "Too Many Losing Heroines! [NL]",
                volumeNumber = 2.0
            )

        assertEquals(
            listOf(
                KnownTitle("Make Heroine ga Oosugiru!", isFileName = false),
                KnownTitle("Makiene", isFileName = true)
            ),
            book.otherTitles
        )
        assertFalse(book.needsCheck)
    }

    @Test
    fun `si la serie y el titulo interno coinciden el nombre no hace dudar`() {
        val book =
            recognize(
                fileName = "[CoA]Youzitsu Vol 15.5 EpubVersion by CrazyBerzerk.epub",
                title = "COTE 2nd Year [LN] - Vol 04.5",
                series = "COTE 2nd Year [LN]",
                volumeNumber = 4.5
            )

        assertEquals("COTE 2nd Year", book.title)
        assertEquals(4.5, book.volumeNumber)
        assertFalse(book.needsCheck)
        assertEquals(KnownTitle("Youzitsu", isFileName = true), book.otherTitles.single())
    }

    @Test
    fun `si dos pistas dan tomos distintos hay que comprobarlo`() {
        // Calibre pone el tomo 1 cuando nadie lo escribe.
        assertTrue(
            recognize("Overlord 03.epub", "Overlord", "Overlord", volumeNumber = 1.0).needsCheck
        )
        assertTrue(
            recognize("Overlord.epub", "Overlord Vol 3", "Overlord", volumeNumber = 1.0).needsCheck
        )
        assertTrue(recognize("Overlord 04.epub", title = "Overlord Vol. 3").needsCheck)
    }

    @Test
    fun `sin datos internos usa el nombre del archivo`() {
        val book = recognize("m4k3ine001.epub")

        assertEquals("makeine", book.title)
        assertEquals(1.0, book.volumeNumber)
        assertFalse(book.needsCheck)
        assertEquals(emptyList<KnownTitle>(), book.otherTitles)
    }

    @Test
    fun `lee el tomo escrito de varias formas`() {
        val volumes =
            mapOf(
                "Overlord Vol 3" to 3.0,
                "Overlord vol.03" to 3.0,
                "Overlord_v3" to 3.0,
                "Overlord - Tomo 3" to 3.0,
                "Overlord, Volumen 3 [Grupo]" to 3.0,
                "Overlord Volume 3 - La guerra" to 3.0,
                "Overlord 03" to 3.0,
                "Overlord #3" to 3.0,
                "03 - Overlord" to 3.0,
                "3. Overlord" to 3.0,
                "Overlord-T12-Grupo" to 12.0,
                "Overlord 3.5" to 3.5,
                "Overlord Vol 3,5" to 3.5,
                "Vol 3 - Overlord" to 3.0,
                "[Grupo] Overlord 3 (2021)" to 3.0
            )

        for ((name, volume) in volumes) {
            val book = recognize("$name.epub")
            assertEquals(name, "Overlord", book.title)
            assertEquals(name, volume, book.volumeNumber)
        }
    }

    @Test
    fun `un numero que es parte del titulo no es un tomo`() {
        for (title in listOf("1984", "100 años de soledad", "Fahrenheit 451", "86")) {
            val book = recognize("libro.epub", title = title)
            assertEquals(title, book.title)
            assertEquals(title, null, book.volumeNumber)
        }
        assertEquals("86", recognize("86 01.epub").title)
        assertEquals(4.0, recognize("a.epub", title = "COTE 2nd Year Vol 4").volumeNumber)
    }

    @Test
    fun `con titulo interno y sin tomo es un libro suelto`() {
        val book = recognize("x91k.epub", title = "El Principito")

        assertEquals("El Principito", book.title)
        assertEquals(null, book.volumeNumber)
        assertEquals(SeriesKind.OTHER, book.kind)
        assertFalse(book.needsCheck)
    }

    @Test
    fun `lo que no se puede deducir queda por comprobar`() {
        assertTrue("solo el nombre, sin tomo", recognize("x91k.epub").needsCheck)
        assertTrue("serie sin tomo", recognize("a.epub", "Extras", "Overlord").needsCheck)
    }

    @Test
    fun `un nombre que solo es un numero toma el titulo de la carpeta`() {
        val book = recognize("01.epub", folderName = "Makeine")

        assertEquals("Makeine", book.title)
        assertEquals(1.0, book.volumeNumber)
        assertTrue(book.needsCheck)
    }

    @Test
    fun `sin ninguna pista queda el nombre del archivo`() {
        assertEquals("01", recognize("01.epub").title)
        assertEquals("[Vlady]", recognize("[Vlady].epub").title)
    }

    @Test
    fun `un titulo interno de relleno no cuenta`() {
        assertEquals("Overlord", recognize("Overlord 3.epub", title = "Unknown").title)
        assertEquals("Overlord", recognize("Overlord 3.epub", title = "Sin título").title)
        assertEquals("Overlord", recognize("Overlord 3.epub", title = "  ").title)
    }

    @Test
    fun `reconoce una light novel por el genero`() {
        val clues =
            BookClues(fileName = "a.epub", title = "Kitchen", subjects = listOf("Novela Ligera"))
        assertEquals(SeriesKind.LIGHT_NOVEL, recognizeBook(clues).kind)
    }

    @Test
    fun `dos formas de escribir un titulo dan la misma clave`() {
        assertEquals(
            titleKey("¡Demasiadas Heroína Perdedoras!"),
            titleKey("demasiadas heroina  perdedoras")
        )
        assertEquals(titleKey("Re:Zero"), titleKey("Re Zero"))
        assertNotEquals(titleKey("か"), titleKey("が"))
        assertNotEquals(titleKey("!!!"), titleKey("???"))
    }

    private fun recognize(
        fileName: String,
        title: String? = null,
        series: String? = null,
        volumeNumber: Double? = null,
        folderName: String? = null
    ) = recognizeBook(
        BookClues(
            fileName = fileName,
            folderName = folderName,
            title = title,
            series = series,
            volumeNumber = volumeNumber
        )
    )
}
