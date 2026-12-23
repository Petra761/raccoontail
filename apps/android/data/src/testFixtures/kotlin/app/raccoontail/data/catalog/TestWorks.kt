package app.raccoontail.data.catalog

import app.raccoontail.domain.CatalogSource
import app.raccoontail.domain.CatalogTitle
import app.raccoontail.domain.CatalogWork
import app.raccoontail.domain.SeriesKind
import app.raccoontail.domain.TitleType

/** Una obra de prueba con su título romanizado y, si se da, el inglés. */
fun testWork(
    romaji: String,
    english: String? = null,
    kind: SeriesKind = SeriesKind.LIGHT_NOVEL,
    source: CatalogSource = CatalogSource.ANILIST,
    author: String? = null
) = CatalogWork(
    source = source,
    externalId = romaji,
    kind = kind,
    titles =
        listOfNotNull(
            CatalogTitle(romaji, TitleType.ROMAJI),
            english?.let { CatalogTitle(it, TitleType.ENGLISH) }
        ),
    authors = listOfNotNull(author),
    coverUrl = "https://catalogo/$romaji.jpg"
)

val MAKEINE = testWork("Make Heroine ga Oosugiru!", "Too Many Losing Heroines!")

val COTE_SECOND_YEAR =
    testWork(
        "Youkoso Jitsuryoku Shijou Shugi no Kyoushitsu e: 2-nensei-hen",
        "Classroom of the Elite: 2nd Year"
    )
