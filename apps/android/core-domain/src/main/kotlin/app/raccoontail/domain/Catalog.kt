package app.raccoontail.domain

import kotlinx.serialization.Serializable

/** Catálogos en línea que consulta la app. */
enum class CatalogSource {
    ANILIST,
    MANGAUPDATES,
    OPEN_LIBRARY
}

/** Qué clase de título es cada uno de los que tiene una obra o una serie. */
enum class TitleType {
    /** Japonés escrito con nuestras letras. */
    ROMAJI,

    /** En su idioma y escritura originales. */
    NATIVE,
    ENGLISH,
    SPANISH_OFFICIAL,
    SPANISH_FAN,

    /** Otro nombre que da el catálogo, sin decir de qué clase es. */
    SYNONYM,

    /** Sacado del nombre del archivo. */
    FILE_NAME,

    /** Escrito dentro del libro o por el usuario. */
    OTHER;

    /** Solo puede venir de un catálogo: se quita si la obra resulta ser otra. */
    val isFromCatalog: Boolean
        get() = this == ROMAJI || this == NATIVE || this == ENGLISH || this == SYNONYM
}

@Serializable
data class CatalogTitle(val text: String, val type: TitleType)

/**
 * Una obra tal como la describe un catálogo.
 *
 * @property externalId su identificador en ese catálogo.
 * @property titles nunca está vacía.
 * @property pageUrl su página en el catálogo, para dar el crédito.
 */
@Serializable
data class CatalogWork(
    val source: CatalogSource,
    val externalId: String,
    val kind: SeriesKind,
    val titles: List<CatalogTitle>,
    val authors: List<String> = emptyList(),
    val year: Int? = null,
    val coverUrl: String? = null,
    val pageUrl: String? = null
) {
    /** El romanizado o, si no tiene, el primero que da el catálogo. */
    val mainTitle: String
        get() = titleOf(TitleType.ROMAJI) ?: titles.first().text

    /** Otro nombre para reconocerla. Es `null` si no hay ninguno distinto. */
    val secondTitle: String?
        get() = secondTitleFor(mainTitle, titles)

    private fun titleOf(type: TitleType) = titles.find { it.type == type }?.text
}

/** De qué clase es el nombre que acompaña al principal, por orden de preferencia. */
private val SECOND_TITLE_TYPES =
    listOf(TitleType.ENGLISH, TitleType.ROMAJI, TitleType.SYNONYM, TitleType.NATIVE)

/**
 * El nombre de [titles] que mejor acompaña a [mainTitle], o `null` si no hay ninguno que sirva.
 *
 * De los sinónimos solo cuentan los escritos con nuestras letras: los catálogos los dan en muchos
 * idiomas, y uno en tailandés no ayuda a reconocer la serie.
 */
fun secondTitleFor(mainTitle: String, titles: List<CatalogTitle>): String? {
    val others =
        titles.filter { title ->
            titleKey(title.text) != titleKey(mainTitle) &&
                (title.type != TitleType.SYNONYM || title.text.isInLatinLetters())
        }
    return SECOND_TITLE_TYPES.firstNotNullOfOrNull { type -> others.find { it.type == type } }?.text
}

private fun String.isInLatinLetters(): Boolean = filter { it.isLetter() }
    .all { Character.UnicodeScript.of(it.code) == Character.UnicodeScript.LATIN }
