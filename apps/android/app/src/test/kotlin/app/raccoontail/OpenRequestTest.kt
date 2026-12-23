package app.raccoontail

import app.raccoontail.data.voice.VoiceContract
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

private const val VIEW = "android.intent.action.VIEW"

class OpenRequestTest {
    @Test
    fun `abrir un archivo desde otra app abre ese libro`() {
        assertEquals(
            OpenRequest.Book("content://archivos/7"),
            openRequest(VIEW, "content://archivos/7")
        )
    }

    @Test
    fun `solo se aceptan archivos que comparte otra app`() {
        // Con file:// otra app podría señalar los archivos privados de esta.
        assertNull(openRequest(VIEW, "file:///data/data/app.raccoontail/databases/collection.db"))
        assertNull(openRequest(VIEW, "https://ejemplo.com/a.epub"))
        assertNull(openRequest(VIEW, null))
    }

    @Test
    fun `la notificacion de la voz no elige el libro`() {
        assertEquals(
            OpenRequest.VoiceBook,
            openRequest(VoiceContract.ACTION_OPEN_READER, "content://otro/libro")
        )
    }

    @Test
    fun `abrir la app desde su icono no abre ningun libro`() {
        assertNull(openRequest("android.intent.action.MAIN", null))
    }
}
