package app.raccoontail.navigation

import androidx.navigation3.runtime.NavKey
import app.raccoontail.flight.BooksEntrance
import app.raccoontail.flight.CoverPlaces
import app.raccoontail.flight.LastTouch
import app.raccoontail.identify.workPlace

/**
 * El camino de los libros nuevos por las pantallas que los corrigen: de la revisión a su grupo,
 * a buscarlos en el catálogo, a elegir sus datos o a completarlos a mano.
 *
 * Los libros vuelan de una a otra. Desde las demás pantallas de la app, estas entran como una
 * hoja.
 *
 * @param animates en `false` nada se mueve.
 */
class Corrections(
    private val backStack: MutableList<NavKey>,
    lastTouch: LastTouch,
    private val animates: () -> Boolean
) {
    // Dónde están las portadas de cada pantalla.
    val reviewPlaces = CoverPlaces(lastTouch)
    val groupPlaces = CoverPlaces(lastTouch)
    val searchPlaces = CoverPlaces(lastTouch)
    val editPlaces = CoverPlaces(lastTouch)

    // Y cómo llegan los libros a cada una.
    val group = BooksEntrance()
    val search = BooksEntrance()
    val details = BooksEntrance()
    val edit = BooksEntrance()

    fun openGroup(fileIds: List<Long>) = open(ReviewGroupRoute(fileIds), fileIds)

    /** Va a completar los datos a mano. Si se venía de ahí, vuelve. */
    fun editByHand(fileIds: List<Long>) = openOrReturnTo(EditBooksRoute(fileIds), fileIds)

    /** Va a buscarlos en el catálogo. Si se venía de ahí, vuelve. */
    fun identify(target: IdentifyRoute) = openOrReturnTo(target, target.fileIds)

    /** @param books los libros de la búsqueda, que se llevan con ellos la portada de la obra. */
    fun choose(target: IdentifyRoute, entryId: Long, books: List<Long>) =
        open(IdentifyDetailsRoute(target, entryId), books + workPlace(entryId))

    /** Cierra [route], si sigue abierta. */
    fun close(route: NavKey) {
        if (route == backStack.last()) prepareToLeave(backStack.getOrNull(backStack.lastIndex - 1))
        backStack.close(route)
    }

    /** Ya se guardó: vuelve a la pantalla desde la que se empezó a corregir. */
    fun finish() {
        if (backStack.last().isCorrection) prepareToLeave(backStack.last { !it.isCorrection })
        backStack.closeCorrection()
    }

    private fun openOrReturnTo(route: NavKey, books: List<Long>) {
        if (route !in backStack) {
            open(route, books)
        } else {
            prepareToLeave(route)
            backStack.openOrReturnTo(route)
        }
    }

    private fun open(route: NavKey, books: List<Long>) {
        val current = backStack.last()
        if (current == route) return
        entranceOf(route)?.enter(placesOf(current, route), books, animates())
        backStack.open(route)
    }

    private fun prepareToLeave(next: NavKey?) {
        val current = backStack.last()
        entranceOf(current)?.leave(placesOf(next, current), animates())
    }

    private fun entranceOf(route: NavKey): BooksEntrance? = when (route) {
        is ReviewGroupRoute -> group
        is IdentifyRoute -> search
        is IdentifyDetailsRoute -> details
        is EditBooksRoute -> edit
        else -> null
    }

    /** Los sitios de [route], si en ella están los mismos libros que en [other]. */
    private fun placesOf(route: NavKey?, other: NavKey): CoverPlaces? = when (route) {
        // Los tomos del estante se numeran aparte: aquí serían otros libros.
        is ReviewRoute -> reviewPlaces.takeIf { other.hasNewBooks }

        is ReviewGroupRoute -> groupPlaces.takeIf { other.hasNewBooks }

        is IdentifyRoute -> searchPlaces

        is EditBooksRoute -> editPlaces

        else -> null
    }
}

/** En ella hay archivos en revisión, y no una serie o un tomo del estante. */
private val NavKey.hasNewBooks: Boolean
    get() =
        when (this) {
            is IdentifyRoute -> fileIds.isNotEmpty()
            is IdentifyDetailsRoute -> target.fileIds.isNotEmpty()
            else -> true
        }
