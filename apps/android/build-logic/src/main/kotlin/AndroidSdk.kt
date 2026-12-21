/**
 * Versiones de Android que usan todos los módulos de Android.
 *
 * - [MIN]: la más antigua en la que se instala la app. Android 14 (nivel 34),
 *   la del celular del usuario. Decisión del 20-12-2026 en docs/arquitectura.md.
 * - [TARGET]: la versión para la que la app está probada; Android activa sus
 *   comportamientos nuevos según este número.
 * - [COMPILE] y [COMPILE_MINOR]: la versión de Android con la que se compila
 *   el código (37.2). Compose pide al menos la 37.1.
 */
object AndroidSdk {
    const val MIN = 34
    const val TARGET = 37
    const val COMPILE = 37
    const val COMPILE_MINOR = 2
}

/** Versión de Java con la que se compila todo el proyecto. */
const val JAVA_VERSION = 17
