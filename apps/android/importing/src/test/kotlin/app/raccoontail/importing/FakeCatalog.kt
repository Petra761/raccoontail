package app.raccoontail.importing

import app.raccoontail.catalog.Catalog
import app.raccoontail.catalog.catalogClient
import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond

/** Un catálogo que contesta con [answer] y recuerda qué le preguntaron. */
internal class FakeCatalog(
    override val source: CatalogSource,
    var answer: (String) -> List<CatalogWork> = { emptyList() }
) : Catalog {
    val searches = mutableListOf<String>()

    override fun covers(kind: SeriesKind) = kind != SeriesKind.OTHER

    override suspend fun search(text: String, kind: SeriesKind): List<CatalogWork> {
        searches += text
        return answer(text)
    }
}

/** Un servidor de portadas que manda [image] y cuenta las descargas. */
internal class FakeCovers(image: ByteArray) {
    private val engine = MockEngine { respond(image) }
    val client = catalogClient(engine, "prueba")
    val downloads get() = engine.requestHistory.size
}
