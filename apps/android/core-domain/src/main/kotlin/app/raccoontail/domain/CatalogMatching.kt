package app.raccoontail.domain

/** Con menos parecido que este, una obra no se ofrece. Medido con búsquedas reales. */
const val MIN_SIMILARITY = 0.45

/** Parecido mínimo si todas las palabras buscadas están en el título. */
private const val ALL_WORDS_SIMILARITY = 0.6

private const val MAX_OPTIONS = 5

private val WORD = Regex("""[\p{L}\p{N}]+""")

/** @property score cuánto se parece a lo buscado, de 0 a 1. */
data class ScoredWork(val work: CatalogWork, val score: Double)

/** Lo que se sabe de un libro después de preguntar a los catálogos. */
sealed interface LookupResult {
    /** Solo una obra se llama igual: se propone sin preguntar. */
    data class Clear(val work: CatalogWork) : LookupResult

    /** Puede ser alguna de estas: elige el usuario. */
    data class Options(val works: List<ScoredWork>) : LookupResult

    data object NoMatch : LookupResult
}

/** Busca entre [works] la obra de tipo [kind] que se llama [title]. */
fun matchWorks(title: String, kind: SeriesKind, works: List<CatalogWork>): LookupResult {
    val sameKind = works.filter { it.kind == kind }
    val sameTitle =
        sameKind.filter { work -> work.titles.any { titleKey(it.text) == titleKey(title) } }
    sameTitle.singleOrNull()?.let { return LookupResult.Clear(it) }

    val options =
        sameKind
            .map { work -> ScoredWork(work, work.titles.maxOf { titleSimilarity(title, it.text) }) }
            .filter { it.score >= MIN_SIMILARITY }
            .sortedByDescending { it.score }
            .take(MAX_OPTIONS)
    return if (options.isEmpty()) LookupResult.NoMatch else LookupResult.Options(options)
}

/**
 * Cuánto se parecen dos títulos, de 0 a 1, según los pares de letras seguidas que comparten:
 * "casa" tiene "ca", "as" y "sa". Aguanta erratas y abreviaturas.
 */
fun titleSimilarity(query: String, title: String): Double {
    val queryKey = titleKey(query)
    val titleKey = titleKey(title)
    if (queryKey == titleKey) return 1.0

    val queryPairs = queryKey.windowed(2)
    val titlePairs = titleKey.windowed(2).toMutableList()
    val total = queryPairs.size + titlePairs.size
    if (total == 0) return 0.0
    // remove: un par repetido solo cuenta las veces que está en los dos.
    val shared = queryPairs.count { titlePairs.remove(it) }
    val similarity = 2.0 * shared / total

    val words = words(query)
    val hasAllWords = words.isNotEmpty() && words(title).containsAll(words)
    return if (hasAllWords) maxOf(similarity, ALL_WORDS_SIMILARITY) else similarity
}

private fun words(text: String) = WORD.findAll(text).map { titleKey(it.value) }.toSet()

/**
 * Deja una sola vez la obra que dieron dos catálogos: la del primero de la lista. Dos obras
 * que se llaman igual en un mismo catálogo son distintas.
 */
fun List<CatalogWork>.withoutRepeated(): List<CatalogWork> {
    val foundIn = mutableMapOf<Any, CatalogSource>()
    return filter { work ->
        foundIn.getOrPut(work.kind to titleKey(work.mainTitle)) { work.source } == work.source
    }
}
