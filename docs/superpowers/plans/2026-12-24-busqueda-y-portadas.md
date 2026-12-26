# Plan de la búsqueda y las portadas

Fecha de redacción: 24-12-2026

> **Para quien lo ejecute:** seguir las tareas en orden con la skill `superpowers:executing-plans`. Las casillas marcan el avance.

**Objetivo:** encontrar un libro por cualquiera de sus nombres y elegir la portada de un tomo.

**Diseño:** [Diseño de la búsqueda y las portadas](../specs/2026-12-24-busqueda-y-portadas-design.md)

**Cómo se reparte:** `core-domain` decide qué coincide; `data` guarda las búsquedas recientes y las portadas; `app` dibuja la pantalla y la hoja.

**Ejecución:** en la rama `feature/search`, con la prueba escrita antes que el código. Los commits se proponen juntos al final, sin firma del asistente.

## Índice

- [Reglas comunes](#reglas-comunes)
- [Casos que hay que cuidar](#casos-que-hay-que-cuidar)
- [Tarea 1: reglas de búsqueda](#tarea-1-reglas-de-búsqueda)
- [Tarea 2: búsquedas recientes](#tarea-2-búsquedas-recientes)
- [Tarea 3: pantalla de búsqueda](#tarea-3-pantalla-de-búsqueda)
- [Tarea 4: guardar la portada](#tarea-4-guardar-la-portada)
- [Tarea 5: hoja "Cambiar portada"](#tarea-5-hoja-cambiar-portada)
- [Tarea 6: conservar la portada elegida](#tarea-6-conservar-la-portada-elegida)
- [Tarea 7: comprobación y documentos](#tarea-7-comprobación-y-documentos)

## Reglas comunes

- Código en inglés; comentarios, textos y nombres de pruebas en español. Los textos van en `strings.xml`, con `plurals` donde haya cantidades.
- `core-domain` no usa nada de Android. La base de datos sigue en la versión 5.
- Todo lo que se toca mide 48 dp o más, y TalkBack lo nombra.
- Las rutas parten de `apps/android/`; las de Kotlin, del paquete `app/raccoontail/` de cada módulo.

## Casos que hay que cuidar

1. Un título en japonés, o con signos como "Re:Zero": se encuentra y se resalta la parte correcta (tarea 1).
2. Una foto girada, enorme o apaisada: se guarda derecha y pequeña (tarea 4).
3. Android cierra la app mientras se elige la foto: al volver, la portada se cambia igual (tarea 5).
4. Se elige una imagen y se deshace: vuelve la anterior y la descartada no se ofrece (tarea 4).
5. La portada cambia por otra vía antes de tocar "Deshacer": no se pisa (tarea 4).

## Tarea 1: reglas de búsqueda

**Archivos (`core-domain`):** crear `domain/LibrarySearch.kt` y `LibrarySearchTest.kt`.

```kotlin
enum class MatchSource { MAIN_TITLE, OTHER_TITLE, FILE_NAME }
data class SearchMatch(val text: String, val ranges: List<IntRange>, val source: MatchSource)
data class SeriesResult(val series: ShelfSeries, val match: SearchMatch)
data class VolumeResult(val series: ShelfSeries, val volume: ShelfVolume, val match: SearchMatch?)
data class SearchResults(val series: List<SeriesResult>, val volumes: List<VolumeResult>, val pendingCount: Int)
class LibrarySearch(shelf: List<ShelfSeries>, pending: List<PendingBook>) {
    fun find(query: String): SearchResults
}
```

- [x] Pruebas de cada regla del diseño, y verlas fallar
- [x] Código, y verlas pasar

## Tarea 2: búsquedas recientes

**Archivos (`data`):** crear `data/series/RecentSearchesRepository.kt` y su prueba; cambiar `data/di/DataModule.kt`.

```kotlin
class RecentSearchesRepository {
    val searches: Flow<List<String>>
    suspend fun add(search: String)
    suspend fun remove(search: String)
}
```

- [x] Pruebas: la última va primero, no se repiten, solo quedan 8, se borra una, no se guarda una vacía
- [x] Código, y verlas pasar

## Tarea 3: pantalla de búsqueda

**Archivos (`app`):** crear `search/SearchViewModel.kt` y su prueba, y `search/SearchResultRows.kt`; cambiar `search/SearchScreen.kt`, `RaccoonTailApp.kt` y `strings.xml`.

- [x] Prueba del ViewModel: busca mientras se escribe y guarda solo al abrir o al pulsar buscar
- [x] Prueba de la pantalla: recientes con el campo vacío, resultados, aviso de revisión y sin resultados
- [x] Código, y verlas pasar

## Tarea 4: guardar la portada

**Archivos (`data`):** crear `data/series/CoverRepository.kt` y su prueba; cambiar `data/review/CoverFiles.kt` y `data/database/SeriesDao.kt`.

```kotlin
data class FileCover(val path: String, val fileName: String, val language: String?)
data class CoverOptions(val volumeId: Long, val current: String?, val files: List<FileCover>, val catalog: SavedWork?, val user: String?)
class CoverChange
class CoverRepository {
    suspend fun options(volumeId: Long): CoverOptions?
    suspend fun choose(volumeId: Long, path: String, source: CoverSource): CoverChange?
    suspend fun chooseImage(volumeId: Long, imageUri: String): CoverChange?
    suspend fun undo(change: CoverChange)
}
```

- [x] Pruebas: opciones, elegir, imagen del celular, imagen que no se abre, deshacer, limpieza de imágenes antiguas
- [x] Código, y verlas pasar

## Tarea 5: hoja "Cambiar portada"

**Archivos (`app`):** crear `volume/CoverSheet.kt`; cambiar `volume/VolumeActionsViewModel.kt` y su prueba, `volume/VolumeDialogs.kt`, `volume/VolumeMessages.kt` y `strings.xml`. Falta el dibujo `ic_image.xml`.

- [x] Pruebas del ViewModel: abre la hoja, cambia y deshace, avisa si la imagen no se abre
- [x] Código, y verlas pasar

## Tarea 6: conservar la portada elegida

**Archivos (`data`):** cambiar `data/catalog/IdentifyRepository.kt`, `data/review/ApprovalRepository.kt` y sus pruebas.

- [x] Pruebas: deshacer una identificación, unir dos series y deshacer un archivo agregado conservan la portada elegida
- [x] Código, y verlas pasar

## Tarea 7: comprobación y documentos

- [x] `./gradlew spotlessCheck build` pasa
- [x] En el emulador: buscar por título, por número y por archivo; cambiar la portada de las tres formas y deshacer
- [x] Actualizar `CHANGELOG.md`, `docs/interfaz-y-navegacion.md`, `docs/biblioteca-y-estantes.md`, los wireframes y `apps/android/README.md`
- [x] Proponer los commits
