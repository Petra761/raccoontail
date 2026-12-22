# Plan del lector EPUB mínimo

Fecha de redacción: 21-12-2026

**Objetivo:** abrir un EPUB elegido a mano, leerlo por páginas, saltar de capítulo y volver a la misma página.

**Diseño:** [Diseño del lector EPUB mínimo](../specs/2026-12-21-lector-epub-minimo-design.md)

**Ejecución:** en la misma sesión, tarea por tarea. Los commits se proponen al usuario en lista, sin firma del asistente.

## Reglas comunes

- Versiones solo en `libs.versions.toml`: Readium 3.4.0, DataStore 1.3.0, Fragment 1.9.2, desugar 2.1.5, Robolectric 4.18.1.
- Código en inglés, comentarios y textos en español, textos en recursos.
- `./gradlew spotlessApply` tras editar y `./gradlew build` en verde al final.

## Casos que hay que cuidar

1. Girar el celular o que Android cierre la app con el libro abierto: vuelve al libro y a la página, sin cerrarse por error.
2. Volver atrás justo después de pasar página: la última posición se guarda igual.
3. El archivo se movió o se borró: mensaje, no cierre.
4. Índice vacío o con subcapítulos: mensaje o lista con sangría.
5. Libro grande: el cálculo de posiciones no congela la pantalla.

## Tareas

### 1. Posición guardada (`data`)

- [x] Prueba `ReadingPositionRepositoryTest`: sin guardar devuelve `null`; guarda y lee por archivo sin mezclar dos libros; el último libro abierto se conserva al crear otro repositorio sobre el mismo archivo.
- [x] `ReadingPositionRepository`: `suspend position(bookUri: String): String?`, `suspend savePosition(bookUri: String, locatorJson: String)`, `val lastBook: Flow<LastBook?>`, `suspend saveLastBook(book: LastBook)`; `data class LastBook(val uri: String, val title: String)`.

### 2. Abrir el EPUB (`reader`)

- [x] Prueba `BookOpenerTest` con un EPUB creado en la prueba: título, orden e índice; un archivo de texto da `UNSUPPORTED`; una ruta inexistente da `UNREADABLE`.
- [x] `BookOpener.open(uri: Uri): OpenBookResult` (`Opened(publication)` o `Failed(error: OpenBookError)`), en segundo plano y con las posiciones ya calculadas.

### 3. Índice (`reader`)

- [x] Prueba `TableOfContentsTest`: aplana los subcapítulos con su nivel y elige el capítulo actual, también en una página sin entrada propia y antes del primer capítulo.
- [x] `Publication.tableOfContentsEntries(): List<TocEntry>` y `currentEntryIndex(entries, readingOrderIndex): Int?`.

### 4. Pantalla del lector (`reader`)

- [x] `ReaderViewModel`, `ReaderScreen(bookUri, onBack)`, páginas con `EpubNavigatorFragment`, controles e índice.

### 5. Entrada (`app`)

- [x] `ReaderRoute(bookUri)`, botones provisionales y `MainActivity` como `FragmentActivity`, que descarta los fragments restaurados.

### 6. Cierre

- [x] `./gradlew build`, prueba en el celular con el EPUB real, `CHANGELOG.md` y README de `apps/android/`.
