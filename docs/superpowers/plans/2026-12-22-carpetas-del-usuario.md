# Plan de las carpetas del usuario

Fecha de redacción: 22-12-2026

**Objetivo:** que la app encuentre los EPUB de las carpetas elegidas y los reconozca aunque se muevan, sin tocar ningún archivo.

**Diseño:** [Diseño de las carpetas del usuario](../specs/2026-12-22-carpetas-del-usuario-design.md)

**Cómo se reparte:** `core-domain` calcula la huella; `data` guarda carpetas y archivos y decide si un archivo es nuevo o se mudó; `folders` habla con Android (listar, leer, permisos, WorkManager); `app` tiene las pantallas.

**Ejecución:** tarea por tarea, con la prueba escrita antes que el código. Los commits se proponen al usuario en lista, sin firma del asistente.

## Reglas comunes

- Versiones solo en `libs.versions.toml`: WorkManager 2.12.0, `androidx.hilt` 1.4.0 y Room 2.8.5.
- Código en inglés; comentarios, textos y nombres de pruebas en español.
- La app nunca pide permiso de escritura.
- `./gradlew spotlessApply` tras editar y `./gradlew build` en verde al terminar.
- Las rutas de este plan parten de `apps/android/`.

## Casos que hay que cuidar

1. Mover un libro con el lector o la voz abiertos: su progreso sigue en el mismo registro (tareas 2 y 3).
2. Copiar un libro, abrir la app y borrar el original después: el progreso pasa a la copia (tarea 3).
3. Archivo a medio copiar, o que no se puede leer: se salta y se reintenta en la siguiente revisión, sin detener las demás (tarea 4).
4. Agregar una carpeta mientras se revisa otra: también se revisa (tarea 5).
5. Carpeta borrada, tarjeta retirada o permiso perdido: aviso, sin cerrarse la app ni perder progreso (tareas 3 y 4).

## Tareas

### 1. Huella (`core-domain`)

**Archivos:** `core-domain/src/main/kotlin/app/raccoontail/domain/Fingerprint.kt` y `FingerprintTest.kt`.

**Deja listo:**

- `const val FINGERPRINT_BLOCK_BYTES = 65_536`
- `fun fingerprint(sizeBytes: Long, start: ByteArray, end: ByteArray): String`

**Pruebas:**

- [x] `la huella de un archivo corto`: `"hola"` da `1-4-b221d9dbb083a7f33428d7c2a3c3198ae925614d70210e28716ccaa7cd4ddb79`.
- [x] `la huella de un archivo vacio`: `1-0-e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855`.
- [x] `cambia si cambia el inicio, el final o el tamano`.

**Pasos:** pruebas en rojo, código, `./gradlew :core-domain:test` en verde.

### 2. Dirección anterior (`data`, `reader`, `voice`)

**Archivos:** `FileEntities.kt`, `BookFileDao.kt`, `RaccoonTailDatabase.kt`, `ReadingPositionRepository.kt`, `ReaderViewModel.kt`, `VoiceService.kt`, `data/schemas/…/2.json` y el diagrama `coleccion.dbml`.

**Deja listo:**

- Columna `previous_document_uri` (texto, opcional, con índice) y base de datos en versión 2, con migración automática de Room.
- `BookFileDao.byUri` busca por la dirección actual y, si no hay, por la anterior.
- `suspend fun ReadingPositionRepository.currentUri(bookUri: String): String`: dirección vigente; la misma si no se conoce. El lector y la voz la usan al abrir el archivo.

**Pruebas (Robolectric):**

- [x] `actualizar la base de datos conserva los archivos y su progreso`: de la versión 1 a la 2, con `room-testing`.
- [x] `un libro que se mudo guarda su posicion en el mismo archivo`: guardar con la dirección anterior no crea otra fila.
- [x] `la direccion actual manda sobre la anterior`: otro archivo ocupa la dirección vieja y cada uno conserva lo suyo.

**Pasos:** pruebas en rojo, código, `./gradlew :data:testDebugUnitTest :reader:testDebugUnitTest :voice:testDebugUnitTest` en verde.

### 3. Carpetas y reconocimiento (`data`)

**Archivos:** `data/src/main/kotlin/app/raccoontail/data/database/WatchedFolderDao.kt`; `BookFileDao.kt`, `ReadingProgressDao.kt`; paquete nuevo `data/folders/` con `WatchedFolderRepository.kt` y `FolderFilesRepository.kt`, y sus pruebas.

**Deja listo:**

- `data class WatchedFolder(id: Long, treeUri: String, name: String, hasAccess: Boolean, bookCount: Int, lastScannedAt: Instant?)`
- `data class NewFile(uri: String, name: String, folderName: String, relativePath: String)`: archivo presente en una carpeta, sin tomo y sin ignorar.
- `data class FoundFile(uri: String, name: String, relativePath: String, sizeBytes: Long, modifiedAt: Instant)`
- `WatchedFolderRepository`: `folders: Flow<List<WatchedFolder>>`, `newFiles: Flow<List<NewFile>>`, `suspend fun all(): List<WatchedFolder>`, `suspend fun add(treeUri: String, name: String): Long`, `suspend fun chooseAgain(folderId: Long, treeUri: String, name: String)`, `suspend fun remove(folderId: Long)`, `suspend fun markWithoutAccess(folderId: Long)`, `suspend fun markScanned(folderId: Long)`.
- `FolderFilesRepository`: `suspend fun markMissing(folderId: Long, foundUris: Set<String>)`, `suspend fun needsFingerprint(file: FoundFile): Boolean`, `suspend fun save(folderId: Long, file: FoundFile, fingerprint: String?): Boolean` (verdadero si es nuevo), `suspend fun looseWithoutFingerprint(): List<String>`, `suspend fun saveFingerprint(uri: String, fingerprint: String)`, `suspend fun joinTwins()`.

**Decisiones:**

- Al unir gemelos se conserva la fila que ya tiene tomo; si ninguna lo tiene, la del archivo de la carpeta cuando el otro es suelto, y la del no encontrado en los demás casos. Si las dos tienen tomos distintos, no se unen.
- Quitar una carpeta marca sus archivos como no encontrados antes de borrar su fila.

**Pruebas (Robolectric):**

- [x] `un archivo desconocido entra como nuevo` y `volver a verlo no lo repite`.
- [x] `un archivo movido conserva su progreso`: mismo `id`, dirección y ruta nuevas, dirección anterior guardada.
- [x] `un archivo cambiado en su lugar conserva su progreso y recibe otra huella`.
- [x] `un archivo que ya no esta queda como no encontrado` y `si vuelve deja de estarlo`.
- [x] `un archivo suelto se une al de la carpeta`: antes y después de que la carpeta lo conozca.
- [x] `al unir dos archivos queda el progreso mas reciente y todos los marcadores`.
- [x] `borrar el original despues de copiarlo pasa el progreso a la copia`.
- [x] `dos copias presentes siguen siendo dos archivos`.
- [x] `quitar una carpeta conserva el progreso` y `quedarse sin acceso conserva el progreso`; al volver, todo está presente.
- [x] `la lista de nuevos no incluye ignorados, con tomo ni no encontrados`.

**Pasos:** pruebas en rojo, código, `./gradlew :data:testDebugUnitTest` en verde.

### 4. Leer las carpetas (`folders`)

**Archivos:** `folders/build.gradle.kts` (Hilt y pruebas) y, en `folders/src/main/kotlin/app/raccoontail/folders/`, `FolderReader.kt`, `FileFingerprinter.kt`, `FolderScanner.kt` y `FolderLocation.kt`, con sus pruebas.

**Usa:** `fingerprint` (tarea 1) y los dos repositorios de la tarea 3.

**Deja listo:**

- `sealed interface FolderListing { data class Listed(files: List<FoundFile>, complete: Boolean); data object NoAccess }`
- `class FolderReader { fun name(treeUri: String): String; suspend fun list(treeUri: String): FolderListing }`
- `class FileFingerprinter { suspend fun fingerprint(uri: String, sizeBytes: Long): String? }`: `null` si no se puede leer o si mide distinto de lo que dice Android.
- `sealed interface ScanProgress { data object Idle; data class Listing(folderName: String); data class Checking(folderName: String, done: Int, total: Int) }`
- `@Singleton class FolderScanner { val progress: StateFlow<ScanProgress>; suspend fun scan(): Int }`: da cuántos archivos nuevos encontró.
- `fun contains(outerTreeUri: String, innerTreeUri: String): Boolean` y `fun folderPath(treeUri: String): String?`, por ejemplo `Libros/Makeine`; `null` si no es del almacenamiento del celular.

**Pruebas (Robolectric, con un `DocumentsProvider` falso):**

- [x] `encuentra los EPUB de las subcarpetas` y salta los demás formatos y lo que empieza con punto.
- [x] `una carpeta que no se puede leer queda sin acceso`.
- [x] `si falla una subcarpeta la lista queda incompleta` y no se marca nada como no encontrado.
- [x] `un archivo ilegible no detiene la revision` y en la siguiente se vuelve a intentar.
- [x] `la huella de un archivo grande usa solo el inicio y el final`.
- [x] `mover un libro entre dos revisiones conserva su progreso`: recorrido completo.
- [x] `una carpeta contiene a sus subcarpetas pero no a la de nombre parecido`: `Libros` no contiene a `Libros2`.

**Pasos:** pruebas en rojo, código, `./gradlew :folders:testDebugUnitTest` en verde.

### 5. Tarea en segundo plano y carpetas elegidas (`folders`, `app`)

**Archivos:** `folders/…/ScanWorker.kt`, `FolderScans.kt` y `FolderChooser.kt`, con sus pruebas; `RaccoonTailApplication.kt`, `MainActivity.kt` y el manifiesto de `app`.

**Primero, comprobar la compatibilidad:** `hilt-work` y su compilador deben funcionar con Kotlin 2.5.0. Si fallan, `ScanWorker` pide sus piezas a Hilt con un `EntryPoint`.

**Deja listo:**

- `class FolderScans { fun scanOnOpen(); suspend fun scanNow(): Int?; fun scheduleDaily() }`: `null` si la revisión falló.
- `sealed interface AddFolderResult { data object Added; data class AlreadyIncluded(folderName: String); data object NoPermission }`
- `class FolderChooser { suspend fun add(treeUri: String): AddFolderResult; suspend fun chooseAgain(folderId: Long, treeUri: String): AddFolderResult; suspend fun remove(folderId: Long) }`: toma y suelta el permiso de lectura y pide una revisión.

**Decisiones:**

- Al abrir la app, si ya hay una revisión pendiente no se pide otra. El botón y agregar una carpeta se ponen en cola detrás de la que esté en curso.
- La diaria usa `PeriodicWorkRequest` de 24 horas con `setRequiresCharging(true)`.

**Pruebas (Robolectric y `work-testing`):**

- [x] `buscar ahora dice cuantos libros nuevos hay`.
- [x] `la revision diaria solo corre mientras carga`.
- [x] `una carpeta dentro de otra vigilada no se agrega` y dice cuál la incluye.
- [x] `una carpeta que contiene a otra vigilada la reemplaza` sin perder progreso.
- [x] `quitar una carpeta suelta su permiso`.

**Pasos:** pruebas en rojo, código, `./gradlew :folders:testDebugUnitTest :app:assembleDebug` en verde.

### 6. Pantallas (`app`)

**Archivos:** `main/MainScreen.kt`, `MainUiState.kt`, `MainViewModel.kt`; `settings/SettingsScreen.kt` y `SettingsViewModel.kt`; paquete nuevo `folders/` con `FoldersScreen.kt`, `FoldersViewModel.kt` y `FolderPicker.kt`; `review/ReviewScreen.kt` y `ReviewViewModel.kt`; `Routes.kt`, `RaccoonTailApp.kt`, `strings.xml` e iconos. Se borra `SampleMainUiState.kt`.

**Deja listo:**

- `sealed interface MainContent { Loading; NoFolders; FirstScan(folderName: String, done: Int, total: Int); NoBooks(folderName: String); Library(newFileCount: Int) }`
- `fun mainContent(folders: List<WatchedFolder>?, newFileCount: Int, progress: ScanProgress): MainContent`

**Textos fijados por los wireframes:** "Elige dónde guardas tus libros", "Elegir carpeta", "Revisando …", "40 de 124 libros", "No encontramos EPUB en …", "Elegir otra carpeta", "Buscar libros nuevos ahora", "Agregar carpeta", "Volver a elegir", "Quitar", "Todo revisado".

**Pruebas:**

- [x] `mainContent`: un caso por cada estado; una carpeta sin acceso no se muestra como carpeta sin EPUB.
- [x] Vistas previas en claro y oscuro de cada estado.

**Pasos:** pruebas en rojo, código, `./gradlew :app:testDebugUnitTest :app:assembleDebug` en verde.

### 7. Cierre

- [x] `./gradlew build` en verde.
- [x] En el celular: instalar encima sin desinstalar, elegir `Libros`, abrir un libro, moverlo y renombrarlo, y comprobar que conserva la página. Con una copia de prueba, no con el libro del usuario. El reinicio lo hace el usuario.
- [x] Medir cuánto tarda la revisión.
- [x] `CHANGELOG.md`, `apps/android/README.md`, pendientes de `docs/arquitectura.md` y `docs/sincronizacion-y-respaldo.md`, y ejemplo "Descargas" de los wireframes.
- [x] Revisión de toda la rama antes de proponer la unión a `develop`.

## Cambios durante la construcción

- **Nombres más claros:** `confirmUnchanged` en lugar de `needsFingerprint`, `onAppOpened` y `scanSoon` en lugar de `scanOnOpen` y `scheduleDaily`, y `FolderChooser.remove` recibe la carpeta entera.
- **Aviso de carpeta sin acceso en la pantalla principal:** sin él, los libros desaparecían de la lista sin explicación (heurísticas 1 y 9).
- **Abrir un archivo de una carpeta ya no actualiza su tamaño ni su fecha:** lo hace la revisión. Si no, un archivo cambiado conservaría la huella vieja.
- **Archivos que solo se leen de corrido** (algunas nubes): no reciben huella y no aparecen.
- **Pruebas y código de las tareas 3 a 5 se escribieron juntos**, no la prueba antes. Para comprobar que las pruebas de reconocimiento detectan fallos se introdujeron cuatro a propósito, y los cuatro se detectaron.
- **Medido en el celular (Android 14):** 124 archivos nuevos de 1 MB, unos 5 segundos; 125 sin cambios, menos de 2. El permiso sobrevivió a reinstalar la app. El reinicio del celular queda por probar.
- **La revisión final encontró cinco fallos**, tres de ellos con pérdida de progreso. Se corrigieron con pruebas que los reproducen (`BookRecognitionTest` y `ReaderViewModelTest`):
  - `BookFinder` (en `data`) reconoce el libro por su huella al abrirlo. Sustituye a `currentUri`, y `FileFingerprinter` pasó de `folders` a `data`.
  - La columna `previous_document_uri` pasó a ser la tabla `previous_address`, que recuerda todas las direcciones.
  - Si el libro ya no se puede leer en su dirección, se prueba con las anteriores.
  - El lector reconoce la voz por el libro y no por la dirección.
