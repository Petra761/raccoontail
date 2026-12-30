package app.raccoontail.ui

import java.io.File
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * Las pantallas se hacen con las piezas de libro del módulo `design`. Esta prueba lee el código
 * de `app` y `reader` y avisa si alguna usa un control de Material tal cual.
 */
class OwnControlsTest {
    private val material = Regex("""androidx\.compose\.(material3?(?:\.\w+)*?)\.(\w+|\*)\s*$""")

    /** Lo que no trae aspecto propio o lo toma del tema de la app. */
    private val allowed =
        setOf(
            "ExperimentalMaterial3Api",
            "Icon",
            "IconButton",
            "IconToggleButton",
            "LocalContentColor",
            "MaterialTheme",
            "Scaffold",
            "Surface",
            "Text",
            // La cola de avisos. Con qué se dibujan lo vigila la otra prueba.
            "SnackbarDuration",
            "SnackbarHost",
            "SnackbarHostState",
            "SnackbarResult"
        )

    private val sources =
        listOf("app", "reader").flatMap { module ->
            File("../$module/src/main/kotlin").walk().filter { it.extension == "kt" }
        }

    @Test
    fun `ninguna pantalla usa un control de Material sin adaptar`() {
        assertTrue("No se encontró el código de las pantallas", sources.size > 50)

        val found =
            sources.flatMap { file ->
                file.readLines().mapNotNull { line ->
                    // Un control con otro nombre ("import ... as ...") sigue siendo el mismo.
                    val name = material.find(line.substringBefore(" as "))?.groupValues?.get(2)
                    name?.takeIf { it !in allowed }?.let { "${file.name}: $it" }
                }
            }

        assertEquals(emptyList<String>(), found)
    }

    @Test
    fun `los avisos se dibujan con la faja de la app`() {
        val found =
            sources
                .filter { "import androidx.compose.material3.SnackbarHost\n" in it.readText() }
                .filterNot { "NoticeBand(" in it.readText() || "NoticeObi(" in it.readText() }
                .map { it.name }

        assertEquals(emptyList<String>(), found)
    }
}
