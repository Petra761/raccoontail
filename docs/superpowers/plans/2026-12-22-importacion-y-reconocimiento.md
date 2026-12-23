# Plan de la importación y el reconocimiento

Fecha de redacción: 22-12-2026

**Objetivo:** que los EPUB encontrados pasen a ser series con sus tomos en orden, con revisión del usuario.

**Diseño:** [Diseño de la importación y el reconocimiento](../specs/2026-12-22-importacion-y-reconocimiento-design.md)

**Cómo se reparte:** `core-domain` deduce obra y tomo y agrupa la lista; `data` lee los datos del EPUB, guarda propuestas, aprueba y deshace; `importing` recorre los archivos nuevos tras cada búsqueda; `app` tiene las pantallas.

**Ejecución:** tarea por tarea en la misma sesión, con la prueba escrita antes que el código. Los commits se proponen al usuario en lista, sin firma del asistente.

## Reglas comunes

- Código en inglés; comentarios, textos y nombres de pruebas en español.
- La app nunca escribe en las carpetas del usuario.
- `./gradlew spotlessApply` tras editar y `./gradlew build` en verde al terminar.
- Los EPUB del usuario no entran al repositorio: las pruebas repiten sus datos en EPUB creados al momento.
- Las rutas de este plan parten de `apps/android/`.

## Casos que hay que cuidar

1. Archivo a medio copiar que entró como dañado y luego se completa: se vuelve a importar (tarea 2).
2. El original de una copia ignorada se borra: el tomo pasa a la copia y deja de estar ignorada (tarea 2).
3. Dos archivos del mismo tomo aprobados a la vez: nunca dos tomos con el mismo número (tareas 1 y 3).
4. Deshacer después de que otro libro entrara en la misma serie: no se pierde ese otro (tarea 3).
5. La versión nueva no se puede abrir al reemplazar: no cambia nada y se avisa (tarea 3).

## Tareas

### 1. Reglas (`core-domain`)

**Archivos:** `BookRecognition.kt`, `TitleParser.kt`, `ReviewList.kt` y sus pruebas.

**Deja listo:**

- `recognizeBook(clues: BookClues): RecognizedBook` con título, tomo, tipo, otros títulos y `needsCheck`.
- `titleKey(title: String): String`: igual para dos formas de escribir el mismo título.
- `reviewList(pending, shelf): List<ReviewEntry>`: grupos, mismo tomo, copias y archivos que no abren.

**Pruebas:** los cinco EPUB de la tabla del diseño, `m4k3ine001`, nombres sin datos internos, contradicciones, libro suelto, repetidos en la misma tanda y unión por otro título conocido.

- [x] Pruebas en rojo, código, `./gradlew :core-domain:test` en verde.

### 2. Datos del EPUB e importación (`data`, `importing`, `folders`)

**Archivos:** `data/book/BookDetailsReader.kt`, `data/book/BookOpener.kt`, `data/review/CoverFiles.kt`, `data/database/ReviewDao.kt`, `data/folders/FolderFilesRepository.kt`, `folders/ScanWorker.kt`, `importing/BookImporter.kt`.

**Deja listo:**

- Base de datos en versión 3: `review_item` gana `needs_check` y `proposed_author`, con migración automática.
- `AfterScan`: lo que se hace al terminar cada búsqueda. Lo cumple `BookImporter`.

- [x] Pruebas en rojo (incluidos los casos 1 y 2 y la migración), código y pruebas de los tres módulos en verde.

### 3. Aprobar, corregir, reemplazar e ignorar (`data`)

**Archivos:** `data/review/ReviewRepository.kt`, `data/database/SeriesDao.kt` y sus pruebas.

- [x] Pruebas en rojo (incluidos los casos 3, 4 y 5), código, `./gradlew :data:testDebugUnitTest` en verde.

### 4. Pantallas (`app`)

**Archivos:** paquetes `review/`, `ignored/`, `series/`, `main/`, `settings/` y `navigation/`.

- [x] Revisión, grupo, completar a mano, reemplazo e ignorados.
- [x] Series y tomos provisionales en la pantalla principal.

### 5. Comprobación

- [x] `./gradlew build` en verde.
- [x] En el celular, con los cinco EPUB: dos series, con los tomos 1, 2 y 5, y 4 y 4.5. La importación se comprobó en el celular; las pantallas, en el emulador.
- [x] Documentos de decisiones, diagrama y `CHANGELOG.md` al día.

### 6. Abrir con (`app`, rama `feature/open-with`)

- [x] Filtro en el manifiesto, apertura en el lector y prueba en el celular.
