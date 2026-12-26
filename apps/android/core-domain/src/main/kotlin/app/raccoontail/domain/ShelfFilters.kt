package app.raccoontail.domain

enum class ShelfOrder {
    LAST_ACTIVITY,
    TITLE
}

/** Los tipos entre los que se filtra. [OTHER] es todo lo que no es light novel. */
enum class KindFilter {
    LIGHT_NOVEL,
    OTHER
}

/**
 * Qué series se ven en el estante. Un grupo vacío no filtra nada. Las opciones de un mismo
 * grupo se suman; entre grupos, se deben cumplir todos.
 */
data class ShelfFilters(
    val onlyFavorites: Boolean = false,
    val kinds: Set<KindFilter> = emptySet(),
    val statuses: Set<ReadingStatus> = emptySet()
) {
    val isEmpty: Boolean get() = this == ShelfFilters()

    fun accepts(series: ShelfSeries): Boolean = (!onlyFavorites || series.isFavorite) &&
        (kinds.isEmpty() || series.kind.filter in kinds) &&
        (statuses.isEmpty() || series.status in statuses)

    private val SeriesKind.filter
        get() = if (this == SeriesKind.LIGHT_NOVEL) KindFilter.LIGHT_NOVEL else KindFilter.OTHER
}

/** Las series que pasan [filters], en el orden [order]. */
fun List<ShelfSeries>.arranged(order: ShelfOrder, filters: ShelfFilters): List<ShelfSeries> {
    val byTitle = filter(filters::accepts).sortedBy { titleKey(it.title) }
    return when (order) {
        ShelfOrder.TITLE -> byTitle
        ShelfOrder.LAST_ACTIVITY -> byTitle.sortedByDescending { it.lastActivityAt }
    }
}
