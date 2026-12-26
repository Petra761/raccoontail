# Plan del núcleo y la base de datos

Fecha de redacción: 22-12-2026

**Objetivo:** guardar la colección y la posición de lectura en una base de datos Room, con reglas y consultas probadas.

**Diseño:** [Diseño del núcleo y la base de datos](../specs/2026-12-22-nucleo-y-base-de-datos-design.md)

**Ejecución:** tarea por tarea, con la prueba escrita antes que el código. Los commits se proponen al usuario en lista, sin firma del asistente.

## Reglas comunes

- Versiones solo en `libs.versions.toml`: Room 2.8.5, KSP 2.3.16, Hilt 2.61 y `androidx.hilt` 1.4.0.
- Código en inglés; comentarios y nombres de pruebas en español.
- `core-domain` sin nada de Android ni de Java que tenga alternativa en Kotlin: fechas con `kotlin.time.Instant`.
- `./gradlew spotlessApply` tras editar y `./gradlew build` en verde al cerrar cada tarea.
- Las rutas de este plan parten de `apps/android/`.

## Casos que hay que cuidar

1. Actualizar desde la 0.1.0 con libros empezados: ninguno pierde su página, y repetir la copia no pisa lo nuevo (tarea 3).
2. Archivo borrado o sin permiso: su progreso se guarda y se conserva aunque Android no dé nombre, tamaño ni fecha (tarea 3).
3. Lector y voz guardan a la vez un libro nuevo: queda una sola fila (tarea 3).
4. Posición guardada ilegible: el libro abre desde el principio, sin cerrarse la app (tarea 3).
5. Tomos sin número, repetidos o como 1.5: el orden y el siguiente siguen teniendo sentido (tarea 1).

## Tareas

### 1. Modelos y reglas (`core-domain`)

**Archivos:** `Series.kt`, `Volume.kt`, `ReadingStatus.kt` y `ContinueReading.kt` en `core-domain/src/main/kotlin/app/raccoontail/domain/`, con sus pruebas; `core-domain/build.gradle.kts` (JUnit).

**Deja listo:**

- `enum class SeriesKind { LIGHT_NOVEL, MANGA, OTHER }`
- `enum class BookFormat { EPUB, PDF, CBZ }`
- `enum class ReadingStatus { PENDING, READING, FINISHED }` y `fun ReadingStatus.advancedTo(next: ReadingStatus): ReadingStatus`
- `data class Volume(id: Long, number: Double?, title: String?, status: ReadingStatus, lastReadAt: Instant?)`
- `data class Series(id: Long, kind: SeriesKind, primaryTitle: String, volumes: List<Volume>)`, con `orderedVolumes`, `isStandalone` y `fun volumeAfter(volume: Volume): Volume?`
- `data class ContinueReading(series: Series, volume: Volume, next: Volume?)` y `fun continueReading(series: List<Series>): List<ContinueReading>`

**Pruebas:**

- [x] `el estado automatico solo avanza`: `PENDING → READING` da `READING`; `FINISHED → READING` da `FINISHED`.
- [x] `los tomos se ordenan por numero y los que no tienen van al final`: `[3, null, 1, 1.5]` da `[1, 1.5, 3, null]`.
- [x] `el siguiente es el de numero mayor mas cercano`: tras 1, con `[1, 1, 3]`, es 3; tras un tomo sin número, `null`.
- [x] `un libro suelto es una serie con un solo tomo sin numero`: con tomo `null` es suelto; con solo el tomo 1, no.
- [x] `aparece la serie con un tomo en lectura`; con varios, el leído más recientemente.
- [x] `al terminar un tomo aparece el siguiente`, contando desde el terminado de número más alto.
- [x] `sin tomo siguiente la serie no aparece`, y tampoco una sin empezar.
- [x] `lo leido mas recientemente va primero`; las series sin fecha, al final.

**Pasos:** pruebas en rojo, código, `./gradlew :core-domain:test` en verde.

### 2. Base de datos (`data`)

**Archivos:**

- `build-logic/src/main/kotlin/raccoontail.android.hilt.gradle.kts`: KSP y Hilt para los módulos que lo pidan.
- `data/src/main/kotlin/app/raccoontail/data/database/`: `RaccoonTailDatabase.kt`, `Converters.kt`, `DataEnums.kt`, `SeriesDao.kt`, `BookFileDao.kt`, `ReadingProgressDao.kt` y las entidades en `FileEntities.kt`, `SeriesEntities.kt`, `ReviewEntities.kt` y `ReadingEntities.kt`.
- `data/src/main/kotlin/app/raccoontail/data/series/SeriesRepository.kt`.
- `data/schemas/`: esquema de la versión 1, generado por Room.
- `docs/diagramas/base-de-datos/coleccion.dbml` y `docs/arquitectura.md`.

**Primero, comprobar la compatibilidad:** Room, KSP y Hilt deben compilar juntos con AGP 9.5.3 y Kotlin 2.5.0 antes de escribir tablas. Si alguno falla, parar y consultar.

**Decisiones de las tablas:**

- Las 12 tablas del MVP con los nombres y columnas del diagrama, más tres cambios: `book_file.folder_id` y `book_file.fingerprint` admiten vacío, y `reading_progress` gana `return_locator_json` (texto, opcional).
- Al borrar una serie se borran sus tomos, títulos y autores enlazados, pero **no** los archivos: su `volume_id` queda vacío. Al borrar un archivo se borran su progreso, marcadores y fila de revisión. Las demás referencias quedan vacías; en particular, quitar una carpeta nunca borra archivos.
- Índice en cada columna que apunta a otra tabla, también en el diagrama.

**Deja listo:**

- `SeriesRepository.series: Flow<List<Series>>`: `lastReadAt` sale del progreso de `last_read_file_id`.
- `SeriesRepository.setStatus(volumeId: Long, status: ReadingStatus)`: cambio a mano, marca `status_set_manually`.
- `SeriesRepository.advanceStatus(volumeId: Long, status: ReadingStatus)`: cambio automático, usa `advancedTo`.
- `fun testDatabase(context: Context): RaccoonTailDatabase` en `data/src/testFixtures/`, en memoria.

**Pruebas (Robolectric):**

- [x] `las series llegan con sus tomos y su ultima lectura`.
- [x] `un tomo terminado a mano sigue terminado al avanzar solo`.
- [x] `quitar una serie conserva sus archivos`: la fila sigue y `volume_id` es `null`.
- [x] `quitar una carpeta conserva sus archivos y su progreso`.
- [x] `un archivo sin carpeta ni huella se puede guardar`.
- [x] `la coleccion sobrevive a cerrar la base de datos`: base en un archivo, cerrar, reabrir y leer lo mismo.

**Pasos:** compatibilidad, pruebas en rojo, código, `./gradlew :data:testDebugUnitTest` en verde, diagrama y arquitectura al día.

### 3. Posición de lectura en Room (`data`)

**Archivos:** `data/reading/ReadingPositionRepository.kt` (reescrito), `data/reading/LegacyPositions.kt`, `data/book/LocatorJson.kt` y sus pruebas.

**Usa:** `RaccoonTailDatabase` y sus DAO (tarea 2).

**Deja listo:**

- `lastBook: Flow<LastBook?>`: archivo con el `updated_at` más reciente.
- `suspend fun position(bookUri: String): Locator?` y `suspend fun returnPosition(bookUri: String): Locator?`
- `suspend fun savePosition(bookUri: String, locator: Locator)` y `suspend fun saveReturnPosition(bookUri: String, locator: Locator?)`
- `suspend fun saveBookDetails(bookUri: String, title: String)`: reemplaza a `saveLastBook`; escribe `embedded_title` y el nombre, el tamaño y la fecha que dé Android.
- `fun String.toLocator(): Locator?`, hoy repetida en `reader` y `voice`.

**Cómo funciona:**

- La primera vez que se guarda algo de un libro se crea su fila en `book_file` en la misma transacción, con el último tramo de la dirección, 0 y 1970. El nombre, el tamaño y la fecha de Android llegan aparte, al abrir el libro: la app que guarda el archivo puede tardar y no debe hacer esperar a los demás (cambio tras la revisión).
- Guardar una posición actualiza `last_read_file_id` si el archivo ya tiene tomo.
- `LegacyPositions` copia lo de la 0.1.0 antes de la primera lectura o escritura, en una transacción que no pisa progreso existente, y después vacía ese DataStore. El último libro recibe la fecha actual; los demás, 1970, porque la real no se conoce.

**Pruebas (Robolectric):**

- [x] Las cuatro pruebas actuales, adaptadas a `Locator` y a la base de datos.
- [x] `lo guardado por la version anterior se copia una sola vez`: posiciones, página de volver y último libro; con progreso más nuevo ya en Room, gana Room.
- [x] `un archivo que ya no existe conserva su posicion`.
- [x] `dos guardados a la vez crean un solo archivo`.
- [x] `una posicion ilegible se ignora`: `position` da `null`.
- [x] `una posicion sin avance total conserva el ultimo conocido`: tras 0.4, guardar una sin él deja 0.4.
- [x] `leer un archivo con tomo lo marca como el ultimo leido`.

**Pasos:** pruebas en rojo, código, `./gradlew :data:testDebugUnitTest` en verde.

### 4. Conectar con Hilt (`app`, `reader`, `voice`)

**Archivos:** `app/RaccoonTailApplication.kt`, `app/di/VoiceServiceModule.kt`, `app/main/MainViewModel.kt`, `data/di/DataModule.kt`, `reader/di/VoiceControlModule.kt`; cambian `MainActivity`, `RaccoonTailApp`, `ReaderScreen`, `ReaderViewModel`, `VoiceService`, `BookReader`, el manifiesto y los `build.gradle.kts`.

**Decisiones:**

- Una sola base de datos y un solo DataStore por app (`@Singleton`). Desaparecen los `create(context)`.
- `ReaderViewModel` recibe `bookUri` al abrirse (inyección asistida) y el resto de Hilt.
- `app` declara cuál es el servicio de voz con el calificador `@VoiceServiceComponent`, definido en `data` junto a `VoiceContract`. `reader` sigue sin conocer a `voice`.
- `MainViewModel` da el último libro y el libro de la voz. Las pantallas se ven y funcionan igual.

**Pasos:**

- [x] Adaptar `ReaderViewModelTest` a `testDatabase`; sus casos no cambian.
- [x] Conectar las piezas y quitar los `create`.
- [x] `./gradlew build` en verde.

### 5. Cierre

- [ ] Prueba en el celular: instalar encima de la versión actual **sin desinstalar**, comprobar que el libro empezado abre en su página, forzar el cierre y repetir. El reinicio del celular lo hace el usuario.
- [x] `CHANGELOG.md` y pendientes de `docs/arquitectura.md` (libros sin serie, ya resuelto).
- [x] Revisión de toda la rama antes de proponer la unión a `develop`.

## Cambios durante la construcción

- **Hilt 2.61 solo entiende hasta Kotlin 2.4.** Se añadió `kotlin-metadata-jvm` con la versión de Kotlin del proyecto, la salida que indica el propio error. Se puede quitar cuando Hilt se actualice.
- **La voz solo guarda si avanzó** (`VoicePositionSaver`): detener una voz en pausa hacía pasar ese libro por el leído más recientemente.
