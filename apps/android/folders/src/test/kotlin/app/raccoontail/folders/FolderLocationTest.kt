package app.raccoontail.folders

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner

private const val STORAGE = "content://com.android.externalstorage.documents/tree"
private const val OTHER_APP = "content://otra.app/tree"

@RunWith(RobolectricTestRunner::class)
class FolderLocationTest {
    @Test
    fun `una carpeta contiene a sus subcarpetas pero no a la de nombre parecido`() {
        assertTrue(contains("$STORAGE/primary%3ALibros", "$STORAGE/primary%3ALibros%2FMakeine"))
        assertTrue(contains("$STORAGE/primary%3ALibros", "$STORAGE/primary%3ALibros"))
        assertFalse(contains("$STORAGE/primary%3ALibros", "$STORAGE/primary%3ALibros2"))
        assertFalse(contains("$STORAGE/primary%3ALibros%2FMakeine", "$STORAGE/primary%3ALibros"))
    }

    @Test
    fun `la raiz de una tarjeta contiene todas sus carpetas y ninguna de otra`() {
        assertTrue(contains("$STORAGE/1A2B-3C4D%3A", "$STORAGE/1A2B-3C4D%3ALibros"))
        assertFalse(contains("$STORAGE/1A2B-3C4D%3A", "$STORAGE/primary%3ALibros"))
    }

    @Test
    fun `de otras apps de archivos solo se sabe si es la misma carpeta`() {
        assertTrue(contains("$OTHER_APP/12", "$OTHER_APP/12"))
        assertFalse(contains("$OTHER_APP/12", "$OTHER_APP/12%2F3"))
        assertNull(folderPath("$OTHER_APP/12"))
    }

    @Test
    fun `la ruta se lee sin el nombre interno del almacenamiento`() {
        assertEquals("Libros/Makeine", folderPath("$STORAGE/primary%3ALibros%2FMakeine"))
        assertNull(folderPath("$STORAGE/1A2B-3C4D%3A"))
    }
}
