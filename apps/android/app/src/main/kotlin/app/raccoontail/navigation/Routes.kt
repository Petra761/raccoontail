package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey
import kotlinx.serialization.Serializable

// Rutas: cada pantalla a la que se puede navegar tiene una. Llevan
// @Serializable para que Android pueda guardar la navegación si cierra la app
// en segundo plano y restaurarla al volver.
//
// Los códigos (V01, V06...) son los del inventario de vistas de
// docs/interfaz-y-navegacion.md.

/** Pantalla principal (V01): la primera al abrir la app. */
@Serializable
data object MainRoute : NavKey

/** Búsqueda (V06). */
@Serializable
data object SearchRoute : NavKey

/** Ficha de serie (V07). Lleva qué serie mostrar. */
@Serializable
data class SeriesRoute(val seriesId: Long) : NavKey

/** Revisión de libros nuevos (V11). */
@Serializable
data object ReviewRoute : NavKey

/** Grupo en revisión (V12). Lleva los archivos que tenía al abrirlo. */
@Serializable
data class ReviewGroupRoute(val fileIds: List<Long>) : NavKey

/** Completar datos (V16) de un archivo o de todo un grupo. */
@Serializable
data class EditBooksRoute(val fileIds: List<Long>) : NavKey

/**
 * Buscar en el catálogo (V14). Lleva qué se identifica: archivos en revisión, una serie del
 * estante o uno solo de sus tomos.
 */
@Serializable
data class IdentifyRoute(
    val fileIds: List<Long> = emptyList(),
    val seriesId: Long? = null,
    val volumeId: Long? = null
) : NavKey

/** Nombre, tomo y portada (V15) de lo que se identifica, con la obra que se eligió. */
@Serializable
data class IdentifyDetailsRoute(val target: IdentifyRoute, val entryId: Long) : NavKey

/** Lector (V21). Lleva la dirección del archivo que dio Android al elegirlo. */
@Serializable
data class ReaderRoute(val bookUri: String) : NavKey

/** Fin del tomo (V25). Se abre encima del lector al pasar de la última página. */
@Serializable
data class EndOfVolumeRoute(val volumeId: Long) : NavKey

/** Ajustes (V17). */
@Serializable
data object SettingsRoute : NavKey

/** Carpetas vigiladas (V18). */
@Serializable
data object FoldersRoute : NavKey

/** Respaldo (V34). */
@Serializable
data object BackupRoute : NavKey

/** Archivos ignorados (V19). */
@Serializable
data object IgnoredFilesRoute : NavKey
