package app.raccoontail.folders

/**
 * Lo que se hace al terminar cada búsqueda de libros, en la misma tarea en segundo plano. Es
 * una interfaz porque lo cumple el módulo de importación, que este no conoce.
 */
fun interface AfterScan {
    suspend fun run()
}
