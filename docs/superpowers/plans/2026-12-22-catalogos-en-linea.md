# Plan de los catálogos en línea

Fecha de redacción: 22-12-2026

> **Para quien lo ejecute:** seguir las tareas en orden con la skill `superpowers:executing-plans`. Las casillas marcan el avance.

**Objetivo:** que cada serie se reconozca por su nombre con AniList, MangaUpdates y Open Library, y que un error se corrija con "Identificar libro".

**Diseño:** [Diseño de los catálogos en línea](../specs/2026-12-22-catalogos-en-linea-design.md)

**Cómo se reparte:** `core-domain` decide qué obra coincide y agrupa la revisión; `core-catalog` consulta los tres catálogos; `data` guarda respuestas, propuestas e identificaciones; `importing` ejecuta la cola y la búsqueda a mano; `app` tiene las pantallas.

**Bibliotecas nuevas:** Ktor 3.6.3 con el motor OkHttp (consultas), kotlinx-serialization-json 1.13.0 (respuestas) y Coil 3.7.0 (miniaturas).

**Ejecución:** tarea por tarea en la rama `feature/catalogs`, con la prueba escrita antes que el código. Los commits se proponen al usuario en lista, sin firma del asistente.

## Índice

- [Reglas comunes](#reglas-comunes)
- [Casos que hay que cuidar](#casos-que-hay-que-cuidar)
- [Tarea 1: reglas de coincidencia](#tarea-1-reglas-de-coincidencia)
- [Tarea 2: los tres catálogos](#tarea-2-los-tres-catálogos)
- [Tarea 3: guardar consultas y propuestas](#tarea-3-guardar-consultas-y-propuestas)
- [Tarea 4: identificar archivos y series](#tarea-4-identificar-archivos-y-series)
- [Tarea 5: cola y búsqueda a mano](#tarea-5-cola-y-búsqueda-a-mano)
- [Tarea 6: pantallas](#tarea-6-pantallas)
- [Tarea 7: comprobación y documentos](#tarea-7-comprobación-y-documentos)

## Reglas comunes

- Código en inglés; comentarios, textos y nombres de pruebas en español.
- `core-domain` y `core-catalog` no usan nada de Android. `data` no conoce `core-catalog`.
- Las pruebas no usan internet: leen respuestas reales recortadas y guardadas en `src/test/resources/`.
- Una obra por consulta. Entre consultas a un mismo catálogo: AniList 2,1 s; MangaUpdates 1 s; Open Library 1,1 s.
- La app se identifica como `RaccoonTail/<versión> (+https://github.com/Petra761/raccoontail)`.
- Opciones: 5 como máximo, con parecido de 0,45 o más. Fallos antes de dejar de intentar: 5.
- `./gradlew spotlessApply` tras editar. Las rutas parten de `apps/android/`; las de Kotlin, del paquete `app/raccoontail/` de cada módulo.

## Casos que hay que cuidar

1. El usuario corrige o aprueba un libro mientras su consulta está en marcha: la respuesta no pisa lo que hizo (tarea 3).
2. El catálogo pide esperar (429) o devuelve algo que no se entiende: se reintenta después y no se pierde ni se repite nada (tareas 2 y 5).
3. La novela y el manga comparten el título en inglés: un libro no se une a la serie equivocada (tarea 1).
4. Deshacer una unión de series: vuelven las dos con sus tomos, estados y progreso (tarea 4).
5. Buscar a mano sin internet, o con un catálogo caído: se ve lo ya consultado o lo del otro catálogo, y se dice qué pasó (tarea 5).

## Tarea 1: reglas de coincidencia

**Archivos (`core-domain`):** crear `domain/Catalog.kt` y `domain/CatalogMatching.kt`; cambiar `domain/ReviewList.kt` y `build.gradle.kts` (plugin de serialización). Mover aquí `CatalogSource` y `TitleType` desde `data/database/DataEnums.kt`. Pruebas: `CatalogMatchingTest.kt` y `ReviewListTest.kt`.

**Deja listo:**

```kotlin
// TitleType gana SYNONYM: otro nombre que da el catálogo.
@Serializable data class CatalogTitle(val text: String, val type: TitleType)

@Serializable data class CatalogWork(
    val source: CatalogSource, val externalId: String, val kind: SeriesKind,
    val titles: List<CatalogTitle>, val authors: List<String> = emptyList(),
    val year: Int? = null, val coverUrl: String? = null, val pageUrl: String? = null
) {
    val mainTitle: String      // el romanizado; si no hay, el primero
    val secondTitle: String?   // el inglés o, si no, el japonés; nunca igual al principal
}

data class ScoredWork(val work: CatalogWork, val score: Double)

sealed interface LookupResult {
    data class Clear(val work: CatalogWork) : LookupResult
    data class Options(val works: List<ScoredWork>) : LookupResult
    data object NoMatch : LookupResult
}

fun titleSimilarity(query: String, title: String): Double
fun matchWorks(title: String, kind: SeriesKind, works: List<CatalogWork>): LookupResult
/** Quita las obras que ya dio un catálogo anterior: mismo tipo y mismo título principal. */
fun List<CatalogWork>.withoutRepeated(): List<CatalogWork>
```

- `titleSimilarity`: coeficiente de Dice sobre los pares de letras de `titleKey`; 0,6 como mínimo si todas las palabras de `query` están en `title`.
- `PendingBook` gana `secondTitle: String?`, `catalogEntryId: Long?`, `lookup: LookupState` (`WAITING`, `DONE`, `FAILED`; por defecto `DONE`) y `optionCount: Int`, con `needsChoice` (hay opciones y ninguna elegida).
- `ShelfSeries` gana `kind`, `secondTitle` y `catalogEntryId`.
- `SeriesGroup.approvable`: sin `needsCheck` ni `needsChoice`, un libro por tomo. `ready`: los de `approvable` que no esperan consulta.
- `ReviewEntry.Suggestion(seriesId, seriesTitle, workTitle: String?, entryId: Long?, optionCount: Int)`, y `reviewList(pending, shelf, suggestions = emptyList())` las pone después de los grupos.
- `SeriesByTitle.get(title, kind, catalogEntryId)`: entre las series con ese título, primero la de la misma obra; nunca una de otra obra conocida; luego la del mismo tipo; al final, una de otro tipo solo si ninguna de las dos es manga.

**Pruebas:**

- [x] `un titulo igual en una sola obra es una coincidencia clara`: "too many losing heroines" con la novela y sus relatos (_Short Stories_) da `Clear` de la novela.
- [x] `el mismo titulo en dos obras pide elegir`: dos obras `OTHER` "La sombra del viento" dan `Options` de 2.
- [x] `solo cuentan las obras del mismo tipo`: la novela y el manga con el mismo título en inglés dan `Clear` de la novela.
- [x] `una abreviatura ofrece la obra parecida`: "COTE 2nd Year" con _Classroom of the Elite: 2nd Year_, _One Year Marriage_ y _Classroom of the Elite: 3rd Year_ da una sola opción, la primera.
- [x] `sin nada parecido no hay coincidencia`: "Youzitsu" da `NoMatch`.
- [x] `hay cinco opciones como maximo`, de mayor a menor parecido.
- [x] `un libro no se une al manga que se llama igual` y `un libro no se une a otra obra del catalogo` (caso 3).
- [x] `lo que espera conexion se aprueba aparte`: está en `approvable`, pero no en `readyBooks`.
- [x] `lo que tiene opciones no se aprueba sin elegir`.
- [x] Verlas fallar, escribir el código y pasar `./gradlew :core-domain:test`.

## Tarea 2: los tres catálogos

**Archivos (`core-catalog`, paquete `catalog/`):** crear `Catalog.kt`, `AniListCatalog.kt`, `MangaUpdatesCatalog.kt`, `OpenLibraryCatalog.kt`, `RequestPacer.kt` y `CatalogClient.kt`; cambiar `build.gradle.kts` y `gradle/libs.versions.toml`. Pruebas de cada catálogo con `ktor-client-mock`, y `RequestPacerTest.kt`.

**Deja listo:**

```kotlin
interface Catalog {
    val source: CatalogSource
    fun covers(kind: SeriesKind): Boolean
    /** @throws CatalogException si no se pudo consultar. */
    suspend fun search(text: String, kind: SeriesKind): List<CatalogWork>
    /** La misma obra con todos sus nombres y autores. */
    suspend fun complete(work: CatalogWork): CatalogWork = work
}

sealed class CatalogException(cause: Throwable? = null) : Exception(cause) {
    class NoConnection(cause: Throwable) : CatalogException(cause)
    class Busy(val retryAfter: Duration?) : CatalogException()
    class Failed(cause: Throwable? = null) : CatalogException(cause)
}

class RequestPacer(interval: Duration, timeSource: TimeSource.WithComparableMarks) {
    suspend fun <T> run(request: suspend () -> T): T   // de una en una y con la espera entre ellas
}

fun catalogClient(engine: HttpClientEngine, userAgent: String): HttpClient
fun catalogs(client: HttpClient): List<Catalog>   // en orden: AniList, MangaUpdates, Open Library
suspend fun HttpClient.downloadCover(url: String): ByteArray
```

- **AniList:** `POST https://graphql.anilist.co`, `type: MANGA`, `format_in` `[NOVEL]` o `[MANGA, ONE_SHOT]`, 10 resultados. Los `synonyms` son `SYNONYM`. Autores: los de papel que empieza por "Story" u "Original Story".
- **MangaUpdates:** `POST /v1/series/search` con `type` `["Novel"]` o `["Manga", "Manhwa", "Manhua"]`. Quita el final " (Novel)". El título es `ROMAJI` y `hit_title`, si es distinto, `SYNONYM`. `complete` lee `GET /v1/series/{id}` y añade `associated` y los autores de tipo `Author`.
- **Open Library:** `GET /search.json` con `q`, `limit=10` y `fields=key,title,author_name,first_publish_year,cover_i`. Portada: `https://covers.openlibrary.org/b/id/<cover_i>-L.jpg`. El título es `OTHER`.

**Pruebas:**

- [x] `AniList da la novela con todos sus nombres`: id `135276`, principal "Make Heroine ga Oosugiru!", segundo "Too Many Losing Heroines!", 2021, autor "Takibi Amamori".
- [x] `MangaUpdates quita la etiqueta de novela del titulo` y `completar una obra trae sus otros nombres y su autor`: "AMAMORI Takibi".
- [x] `Open Library da el libro con su portada`: _La sombra del viento_, 2001, portada `10107644`.
- [x] `una obra sin portada, anio ni titulo en ingles tambien sirve`, en los tres.
- [x] `un 429 avisa cuanto hay que esperar`: `Busy(30.seconds)` con `Retry-After: 30`.
- [x] `una respuesta que no se entiende es un fallo`: HTML con estado 200 da `Failed`. Sin red da `NoConnection`.
- [x] `la app se identifica en cada consulta` y `entre dos consultas pasa el tiempo acordado`.
- [x] Verlas fallar, escribir el código y pasar `./gradlew :core-catalog:test`.

## Tarea 3: guardar consultas y propuestas

**Archivos (`data`):** crear `data/catalog/CatalogRepository.kt`, `data/catalog/LookupRepository.kt` y `data/database/CatalogDao.kt`; cambiar `ReviewDao.kt`, `SeriesDao.kt`, `RaccoonTailDatabase.kt` (versión 4), `ImportRepository.kt`, `ReviewRepository.kt`, `ApprovalRepository.kt`, `CoverFiles.kt` y `SeriesRepository.kt`.

**Deja listo:**

```kotlin
data class SavedWork(val id: Long, val work: CatalogWork, val coverPath: String?)

class CatalogRepository {
    suspend fun save(works: List<CatalogWork>): List<SavedWork>   // actualiza la que ya estaba
    suspend fun byId(entryId: Long): SavedWork?
    suspend fun searchSaved(text: String, kind: SeriesKind): List<SavedWork>
    suspend fun saveCover(entryId: Long, image: ByteArray): String?   // null si no es una imagen
    suspend fun optionsFor(fileIds: List<Long>): List<SavedWork>
}

sealed interface Lookup {
    val title: String
    val kind: SeriesKind
    data class Files(val fileIds: List<Long>, override val title: String, override val kind: SeriesKind) : Lookup
    data class Series(val seriesId: Long, override val title: String, override val kind: SeriesKind) : Lookup
}

class LookupRepository {
    suspend fun waiting(): List<Lookup>
    suspend fun saveResult(lookup: Lookup, result: LookupResult)
    suspend fun saveFailure(lookup: Lookup)
    suspend fun needsCover(lookup: Lookup): Boolean
}
```

- **Migración 3 a 4**, escrita a mano: no cambia tablas; pasa a `PENDING_LOOKUP` lo que estaba `READY`.
- `payload_json` guarda el `CatalogWork` en JSON, igual para los tres catálogos.
- `saveProposal` deja el libro en `PENDING_LOOKUP`, salvo que su título lleve a una serie ya identificada: entonces entra `READY` con esa obra.
- Resultado claro: título principal del catálogo, `proposal_source = CATALOG` y obra elegida. Opciones: filas en `review_match`. Sin coincidencias: `NO_MATCH`. A los 5 fallos: `LOOKUP_FAILED`.
- Una serie entra en `waiting()` si no tiene obra, tiene un archivo con `approved_offline` sin consultar y ninguna sugerencia vista o descartada. Su resultado pone sus archivos en `SUGGESTION`.
- `correct` y `correctAll` quitan opciones y obra, y dejan `READY`.
- Aprobar con obra guarda `catalog_entry_id`, los nombres con su tipo y los autores del catálogo si el libro no trae, con `approved_offline = 0`. Una portada igual a la de la obra es `CoverSource.CATALOG`.

**Pruebas:**

- [x] `actualizar deja los libros en revision esperando la consulta` (migración, con datos conservados).
- [x] `los tomos de una serie se consultan juntos`: tres archivos dan un solo `Lookup.Files`.
- [x] `una coincidencia clara propone el titulo del catalogo` y conserva el tomo de cada archivo.
- [x] `las opciones quedan para que el usuario elija`.
- [x] `la respuesta no pisa lo que el usuario corrigio` y `la respuesta no cambia un libro ya aprobado` (caso 1).
- [x] `a los cinco fallos deja de esperar`.
- [x] `una serie aprobada sin catalogo recibe una sola sugerencia` y `una sugerencia descartada no vuelve`, tampoco al aprobar otro tomo.
- [x] `un tomo nuevo encuentra la serie por el nombre en ingles, sin consultar`.
- [x] `deshacer una aprobacion conserva la obra propuesta`.
- [x] `lo consultado se encuentra por cualquiera de sus nombres`.
- [x] Verlas fallar, escribir el código y pasar `./gradlew :data:testDebugUnitTest`.

## Tarea 4: identificar archivos y series

**Archivos (`data`):** crear `data/catalog/IdentifyRepository.kt` y su prueba; cambiar `SeriesDao.kt`.

**Deja listo:**

```kotlin
enum class CoverChoice { FILE, CATALOG }

class IdentifyRepository {
    /** [volumes]: el tomo de cada archivo. [cover] solo cuenta con un archivo. */
    suspend fun identifyFiles(entryId: Long, title: String, volumes: Map<Long, Double?>, cover: CoverChoice)
    /** Devuelve cómo estaba, para poder deshacerlo. Es `null` si la serie ya no existe. */
    suspend fun identifySeries(seriesId: Long, entryId: Long, title: String): Identification?
    suspend fun undo(identification: Identification)
    suspend fun dismissSuggestion(seriesId: Long)
    suspend fun restoreSuggestion(seriesId: Long)
}

class Identification internal constructor(/** La serie que queda. */ val seriesId: Long /* y la copia de las filas cambiadas */)
```

- Nombres al reidentificar: fuera los de tipo `ROMAJI`, `NATIVE`, `ENGLISH` y `SYNONYM`; se añaden los de la obra y los que traen sus archivos. El título principal anterior se conserva como `OTHER` si no venía de la obra anterior.
- Unir: los tomos pasan a la serie que ya tenía la obra. Si el número coincide, los archivos pasan al tomo de esa serie, que toma el estado más avanzado y el archivo leído más recientemente.
- `undo` vuelve a escribir las filas copiadas con sus mismos identificadores y no toca archivos que entraron después.

**Pruebas:**

- [x] `identificar un libro le pone la obra, el nombre elegido y el tomo`, y deja de estar por comprobar.
- [x] `sin portada en el archivo se usa la del catalogo`.
- [x] `identificar una serie conserva tomos, estados, progreso y marcadores`.
- [x] `identificar otra vez quita los nombres de la obra equivocada`.
- [x] `identificar como una serie que ya esta las une`, con un tomo repetido.
- [x] `deshacer una union devuelve las dos series como estaban` (caso 4).
- [x] `aceptar una sugerencia quita la tarjeta`.
- [x] Verlas fallar, escribir el código y pasar `./gradlew :data:testDebugUnitTest`.

## Tarea 5: cola y búsqueda a mano

**Archivos (`importing`):** crear `CatalogLookup.kt`, `LookupWorker.kt`, `LookupScheduler.kt`, `CatalogSearch.kt` y `di/CatalogModule.kt`; cambiar `BookImporter.kt`, `build.gradle.kts` y añadir `src/main/AndroidManifest.xml` con el permiso `INTERNET`. Mover `TestReview` a `data/src/testFixtures` para usarlo aquí.

**Deja listo:**

```kotlin
class CatalogLookup { suspend fun run(): Boolean }   // false si queda algo por reintentar

class LookupScheduler {
    fun lookUpSoon()
    val isRunning: Flow<Boolean>
}

data class SearchOutcome(val works: List<SavedWork>, val problem: SearchProblem?)
enum class SearchProblem { OFFLINE, SOME_FAILED, ALL_FAILED }

class CatalogSearch {
    suspend fun search(text: String, kind: SeriesKind): SearchOutcome
    suspend fun choose(entryId: Long): SavedWork?   // completa nombres y baja la portada
}
```

- `CatalogLookup` pregunta a los catálogos del tipo en orden y para en la primera coincidencia clara; si no la hay, junta las opciones. Completa la obra antes de guardarla.
- `Busy` de hasta 60 s: espera y repite una vez. `NoConnection` y `Busy` no cuentan como fallo.
- `LookupWorker`: trabajo único `catalog_lookup`, `NetworkType.CONNECTED`, `KEEP` y espera creciente desde 30 s. `BookImporter.run()` lo pide al terminar, así que también sale en cada apertura de la app.
- `CatalogSearch` pregunta a todos los catálogos del tipo y muestra todo lo que devuelven, sin límite de parecido. Si `choose` no puede completar la obra, sirve lo que ya se sabe.

**Pruebas (con catálogos falsos):**

- [x] `con una coincidencia clara no se pregunta al segundo catalogo`.
- [x] `sin coincidencia clara se junta lo de los dos`.
- [x] `los EPUB reales quedan identificados`: _Too Many Losing Heroines!_ sola y "COTE 2nd Year" con una opción.
- [x] `sin internet todo sigue esperando`, y al volver a ejecutar se resuelve.
- [x] `un catalogo caido no impide usar el otro` y `si un libro falla, los demas siguen` (caso 2).
- [x] `buscar sin internet muestra lo ya consultado` y `si falla un catalogo se ve lo del otro` (caso 5).
- [x] `no elegir portada nueva si el archivo trae la suya`: no se descarga nada.
- [x] Verlas fallar, escribir el código y pasar `./gradlew :importing:testDebugUnitTest`.

## Tarea 6: pantallas

**Archivos (`app`):** crear el paquete `identify/` (`IdentifyViewModel.kt`, `IdentifySearchScreen.kt`, `IdentifyDetailsScreen.kt`, `IdentifyForm.kt`) y `ui/components/CatalogCover.kt`; cambiar `navigation/Routes.kt`, `RaccoonTailApp.kt`, los paquetes `review/`, `series/` y `edit/`, `strings.xml` y `build.gradle.kts` (Coil con OkHttp).

**Deja listo:**

```kotlin
/** Uno de los dos: archivos en revisión o una serie del estante. */
@Serializable data class IdentifyRoute(val fileIds: List<Long> = emptyList(), val seriesId: Long? = null) : NavKey
@Serializable data class IdentifyDetailsRoute(val target: IdentifyRoute, val entryId: Long) : NavKey

data class IdentifyForm(val titles: List<String>, val title: String, val volumes: Map<Long, String>, val cover: CoverChoice) {
    val canSave: Boolean
}
fun identifyForm(work: CatalogWork, fileTitle: String?, books: List<PendingBook>, locale: Locale): IdentifyForm
```

Textos fijados:

| Dónde                 | Texto                                                                                              |
| --------------------- | -------------------------------------------------------------------------------------------------- |
| Tarjeta               | "¿Cuál es?" · "1 opción" / "N opciones" · "Elegir"                                                 |
| Tarjeta               | "Espera conexión" o, mientras consulta, "Buscando en el catálogo…" · "Identificar" · "Aprobar así" |
| Tarjeta               | "No se pudo consultar el catálogo" · "Identificar"                                                 |
| Sugerencia            | "¿Es _título_?" · "Sugerencia para _serie_, que ya está en tu estante" · "Descartar" · "Aceptar"   |
| V14 sin conexión      | "Sin conexión. Se muestra lo que ya se consultó antes."                                            |
| V14 con fallo         | "No se pudo consultar uno de los catálogos." / "No se pudo consultar. Inténtalo otra vez."         |
| V14 vacío             | "Nada con ese nombre. Prueba con el título en inglés o en japonés romanizado."                     |
| V15                   | "Nombre principal" · "Tomo" · "Portada" · "Datos de _catálogo_"                                    |
| V15, tomo que ya está | "Ya tienes el tomo N. Al guardar podrás agregarlo o reemplazarlo en la revisión."                  |
| Aviso                 | "Serie identificada" · "Sugerencia descartada", las dos con "Deshacer"                             |

- V14 busca al abrirse y al pulsar buscar en el teclado, no con cada letra. Una búsqueda nueva cancela la anterior.
- Al guardar se cierran V15 y V14. Los avisos con "Deshacer" salen por `ReviewMessages`, como los demás.

**Pruebas:**

- [x] `el nombre principal es el romanizado si no se elige otro` y `se puede elegir el nombre que traia el archivo`, sin nombres repetidos.
- [x] `cada archivo conserva su tomo al identificar un grupo` y `no se guarda con un tomo mal escrito`.
- [x] Verlas fallar, escribir el código y pasar `./gradlew :app:testDebugUnitTest`.
- [x] Recorrer las pantallas en el emulador: claro y oscuro, letra grande y giro de pantalla.

## Tarea 7: comprobación y documentos

- [x] `./gradlew spotlessCheck` y `./gradlew build` en verde.
- [x] En el emulador, con internet real: importar, elegir _Classroom of the Elite: 2nd Year_ para "COTE 2nd Year" y corregir un libro mal reconocido.
- [x] En modo avión: importar, buscar a mano y aprobar; al volver la conexión, la propuesta llega sola.
- [ ] En el celular del usuario, con su autorización: actualizar conservando la colección, y ver las sugerencias de sus dos series.
- [x] Al día: `docs/biblioteca-y-estantes.md` (decisión 3, fuentes y pendientes), `docs/arquitectura.md` (cola, límites y pendientes), `docs/interfaz-y-navegacion.md` (lo construido), `coleccion.dbml` y `CHANGELOG.md`.
- [ ] Proponer al usuario el merge a `develop` y el comentario de cierre del issue, con la nota para la sesión 8 sobre el título en español.
