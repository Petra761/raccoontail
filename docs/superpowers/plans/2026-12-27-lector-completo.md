# Plan del lector completo

Fecha de redacción: 27-12-2026

> **Para quien lo ejecute:** seguir las tareas en orden con la skill `superpowers:executing-plans`. Las casillas marcan el avance.

**Objetivo:** leer una light novel de principio a fin en RaccoonTail, con texto a gusto, ilustraciones completas y el aspecto de la obra que se lee.

**Diseño:** [Diseño del lector completo](../specs/2026-12-27-lector-completo-design.md). Los valores que no se repiten aquí están allí, y el aspecto exacto, en los [mockups](../../diagramas/mockups/README.md).

**Cómo se reparte:** `core-domain` calcula los colores; `design` (módulo nuevo) tiene el tema y las piezas; `data` guarda ajustes, marcadores y la operación de quitar; `reader` dibuja el lector con Readium 3.4.0; `app` une todo y tiene "Fin del tomo" y "Quitar".

**Ejecución:** en la rama `feature/reader-full`, con la prueba escrita antes que el código. Cada tarea termina con su commit local, sin firma del asistente.

## Índice

- [Reglas comunes](#reglas-comunes)
- [Casos que hay que cuidar](#casos-que-hay-que-cuidar)
- [Tarea 1: prueba de la cascada](#tarea-1-prueba-de-la-cascada)
- [Tarea 2: colores de la obra](#tarea-2-colores-de-la-obra)
- [Tarea 3: módulo design](#tarea-3-módulo-design)
- [Tarea 4: controles del lector](#tarea-4-controles-del-lector)
- [Tarea 5: apariencia](#tarea-5-apariencia)
- [Tarea 6: ilustraciones](#tarea-6-ilustraciones)
- [Tarea 7: marcadores e índice](#tarea-7-marcadores-e-índice)
- [Tarea 8: barra de progreso y volver](#tarea-8-barra-de-progreso-y-volver)
- [Tarea 9: elegir archivo y fin del tomo](#tarea-9-elegir-archivo-y-fin-del-tomo)
- [Tarea 10: quitar de la biblioteca](#tarea-10-quitar-de-la-biblioteca)
- [Tarea 11: comprobación y documentos](#tarea-11-comprobación-y-documentos)

## Reglas comunes

- Código en inglés; comentarios, textos y nombres de pruebas en español. Los textos van en `strings.xml`, con `plurals` donde haya cantidades.
- Las rutas parten de `apps/android/`; las de Kotlin, del paquete `app/raccoontail/` de cada módulo.
- `core-domain` no usa nada de Android. `design` solo depende de `core-domain`.
- Todo lo que se toca mide 48 dp o más, y TalkBack lo nombra. Sin animaciones con "reducir movimiento".
- Contraste de 4,5 en los textos y de 3 en las marcas sin texto.
- Nunca se usa `imageFilter` de Readium: cambia los colores de las ilustraciones.
- Pruebas de una parte: `./gradlew :reader:testDebugUnitTest --tests '*Nombre*'`. Al cerrar cada tarea: `./gradlew spotlessApply build`.
- En el celular se instala la copia de prueba (tarea 1), nunca la app real. No se usa el emulador.

## Casos que hay que cuidar

1. La voz guarda su posición justo cuando se quita la serie que lee: al recuperar el archivo no debe volver el progreso (tarea 10).
2. Android cierra la app con el visor o la apariencia abiertos: al volver se está en la misma página, sin fallar (tareas 5 y 6).
3. Un libro sin índice, sin ilustraciones o con una imagen dañada: el lector funciona y lo dice donde toca (tareas 6 y 8).
4. Un salto a la última página para mirar algo: no marca el tomo como terminado, y el fin dice "Fin del tomo" (tarea 9).
5. Un libro que se lee de derecha a izquierda: avanzar desde la última página es deslizar al revés (tarea 9).

## Tarea 1: prueba de la cascada

Responde las preguntas que pueden cambiar el diseño. Su código es desechable, salvo la copia de prueba.

**Archivos:** cambiar `app/build.gradle.kts` y `apps/android/README.md`; probar en `reader/EpubPages.kt` sin guardar el cambio.

- [x] Con `-PcopiaDePrueba`, el `applicationId` lleva el sufijo `.prueba` y la app se llama "RaccoonTail prueba". Sin la propiedad, nada cambia
- [x] Instalarla con `./gradlew :app:installDebug -PcopiaDePrueba` y comprobar que `app.raccoontail` sigue intacta, con `adb shell pm list packages`
- [x] Con `EpubPreferences(scroll = true)`, abrir el EPUB de `tmp/` y anotar:
  - si al final de una parte se pasa a la siguiente deslizando hacia arriba, y si al volver atrás se llega a su final;
  - qué valores da `onPageChanged(pageIndex, totalPages, locator)` en cascada;
  - si `goForward` avanza una pantalla o una parte;
  - si `TapEvent.targetElement` llega al tocar una ilustración, también dentro de un `svg`.
- [x] Decidir: deslizar, o botón "Continuar". Anotarlo en el diseño y contárselo al usuario
- [x] Commit: `chore: permitir instalar una copia de prueba de la app`

**Resultado (27-12-2026):** se pasa de parte deslizando, sin botón.

- Readium no cambia de parte al deslizar hacia arriba. Lo hace la app: si al empezar el gesto ya se veía el final, salta con `go(locator)` a la siguiente, o a la anterior con `progression = 1.0`. `goForward` no sirve: cambia de parte, no de pantalla, y con `disablePageTurnsWhileScrolling = true` no hace nada.
- En cascada `onPageChanged` siempre da la página 0 de 1. Lo que se ve se mide con `evaluateJavascript`: `scrollTop`, `innerHeight` y `scrollHeight`.
- Los bordes no hacen nada por defecto. Se avanza con `window.scrollBy` y un 90 % del alto.
- `targetElement` llega como `ImageElement` con su enlace, y dentro de un `svg`, como `SvgElement`: la dirección se saca del texto de `svg`.
- `DragEvent.End` llega también con cada toque, sin desplazamiento.

## Tarea 2: colores de la obra

**Archivos:**

- `core-domain`: crear `domain/BookPalette.kt` y `BookPaletteTest.kt`; cambiar `domain/SpineColor.kt`, `domain/Shelf.kt` y `SpineColorTest.kt`.
- `data`: cambiar `database/SeriesEntities.kt`, `database/RaccoonTailDatabase.kt`, `database/SeriesDao.kt`, `series/SpineColorRepository.kt`, `series/SeriesRepository.kt`, y las pruebas `MigrationTest.kt` y `SpineColorRepositoryTest.kt`. Room genera `schemas/…/6.json`.
- `docs/diagramas/base-de-datos/coleccion.dbml`.

```kotlin
// SpineColor.kt: el más presente de los vivos a 40 grados o más de tono de [spine]
fun accentColor(colors: List<CoverColor>, spine: Int): Int?

// BookPalette.kt
data class BookPalette(
    val main: Int, val onMain: Int, val accent: Int, val mark: Int, val remaining: Int,
    val background: Int, val onBackground: Int, val onBackgroundSoft: Int,
    val paper: Int, val paperStrong: Int, val sheet: Int, val line: Int,
    val onPaper: Int, val onPaperSoft: Int,
    val page: Int, val onPage: Int
)
/** `null` si la portada no da color: sin calcular, PAPER_SPINE o DARK_SPINE. */
fun bookPalette(spine: Int?, accent: Int?, dark: Boolean): BookPalette?
fun readableOn(color: Int, background: Int, atLeast: Double): Int
fun mix(color: Int, base: Int, part: Double): Int

// Shelf.kt: ShelfVolume gana  val accentColor: Int? = null
```

Valores, como `mix(main, base, parte)`:

| Color                             | Claro          | Oscuro               |
| --------------------------------- | -------------- | -------------------- |
| `background`                      | `F6F6F7`, 0,20 | `10131B`, 0,12       |
| `paper`                           | `FCFAF6`, 0,10 | `1A1E29`, 0,18       |
| `paperStrong`                     | `F1E8DC`, 0,28 | `262B3A`, 0,26       |
| `sheet`                           | `FFFFFF`, 0,03 | `12151D`, 0,09       |
| `line`                            | `CFC4B4`, 0,40 | `5A617A`, 0,40       |
| `onBackground`, `onPaper`         | `1E2130`, 0,14 | `F7F2EA`, sin mezcla |
| `onBackgroundSoft`, `onPaperSoft` | `454A5A`, 0,16 | `C3C8D6`, 0,16       |
| `page`                            | `FFFFFF`, 0,13 | `121212`, 0,13       |
| `onPage`                          | `1B1C20`, 0,12 | `E2DFDA`, sin mezcla |

- Los dos suaves pasan por `readableOn(…, 4.6)`, sobre `background` y sobre `paperStrong`.
- `mark = readableOn(main, paper, 3.0)`; `remaining = mix(mark, paper, 0.30)`; `onMain = spineTextColor(main)`.
- Sin `accent`: `mix(main, FFFFFF, 0.45)`.
- `readableOn` mezcla de 5 en 5 % hacia `14161F` si el fondo es claro (luminancia mayor que 0,3) o hacia `FFFFFF` si no.

- [ ] Pruebas de `accentColor`: elige durazno `FBDECA` si el lomo es `90D4F2`; `null` si todos los tonos están a menos de 40 grados; `null` sin colores vivos
- [ ] Prueba de `bookPalette`, para 36 tonos por 4 luminosidades por 2 saturaciones, en claro y en oscuro: `onPaper` y `onPaperSoft` llegan a 4,5 sobre `paper`, `paperStrong` y `sheet`; `onBackground` y su suave, sobre `background`; `onMain`, sobre `main`; `onPage`, sobre `page`; `mark` llega a 3 sobre `paper`. Los lomos se pasan antes por `spineColor`
- [ ] Prueba: `bookPalette` es `null` con `null`, `PAPER_SPINE` y `DARK_SPINE`
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] Prueba de migración 5 a 6: se añade `volume.accent_color`, los tomos se conservan y `spine_color` queda en `null` para calcularse otra vez
- [ ] `AutoMigration(from = 5, to = 6, spec = RecalculateCoverColors::class)`, con `UPDATE volume SET spine_color = NULL` en `onPostMigrate`
- [ ] Prueba: `fillMissing` guarda los dos colores a la vez. `saveSpineColor(volumeId, coverPath, color, accent: Int?)`
- [ ] Commit: `feat: calcular los colores del lector a partir de la portada`

## Tarea 3: módulo design

**Archivos:**

- Crear `design/build.gradle.kts`, con los plugins `raccoontail.android.library` y `raccoontail.android.compose`; espacio de nombres `app.raccoontail.design`. Añadirlo a `settings.gradle.kts` y como dependencia de `app` y `reader`.
- Mover de `app` a `design`: `ui/theme/*.kt` a `design/theme/`, las dos fuentes de `res/font/` y `ui/components/SystemAnimations.kt`. Cambiar los `import` en `app`.
- Crear en `design/`: `BookTheme.kt`, `Obi.kt`, `Ribbon.kt`, `TabSheet.kt`, `RulerSlider.kt`, `OptionCard.kt`, `NoticeBand.kt` y sus pruebas; los iconos en `res/drawable/design_ic_*.xml`.

```kotlin
/** Colores de la obra; con [palette] en `null`, los de la app. */
@Composable fun BookTheme(palette: BookPalette?, content: @Composable () -> Unit)
val LocalBookColors: ProvidableCompositionLocal<BookColors>   // los campos de BookPalette, como Color

@Composable fun Obi(modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)       // faja con filetes
@Composable fun ObiButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier)
@Composable fun PaperButton(text: String, onClick: () -> Unit, modifier: Modifier = Modifier)      // secundario
@Composable fun Ribbon(marked: Boolean, onToggle: () -> Unit, modifier: Modifier = Modifier)
@Composable fun TabSheet(title: String, onDismiss: () -> Unit, content: @Composable ColumnScope.() -> Unit)
@Composable fun OptionCard(label: String, selected: Boolean, onClick: () -> Unit, modifier: Modifier = Modifier, sample: @Composable () -> Unit)
@Composable fun RulerSlider(label: String, valueText: String, steps: List<Float>, value: Float?, onChange: (Float) -> Unit, modifier: Modifier = Modifier)
@Composable fun NoticeBand(data: SnackbarData)
```

- `BookTheme` también cambia los colores de Material, para que lo que quede de él no desentone.
- `TabSheet` usa por dentro la hoja de Material: trae hechos el gesto de cerrar, el botón de atrás y el foco.
- `RulerSlider` con `value` en `null` no muestra la marca (interlineado "Original").

- [ ] Mover el tema y ver pasar `./gradlew build` sin otro cambio
- [ ] Commit: `chore: llevar el tema a un módulo compartido`
- [ ] Pruebas con Robolectric: `OptionCard` se anuncia como elegida; `RulerSlider` cambia al arrastrar, y con la acción de TalkBack sube un paso; `Ribbon` se anuncia como activada
- [ ] Verlas fallar, escribir las piezas con vista previa en claro, oscuro y letra al 200 %, y verlas pasar
- [ ] Commit: `feat: agregar las piezas de libro`

## Tarea 4: controles del lector

**Archivos:**

- `data`: cambiar `series/SeriesRepository.kt` y su prueba.
- `reader`: crear `ReaderBars.kt`; cambiar `ReaderScreen.kt`, `ReaderViewModel.kt` y su prueba, `VoiceBar.kt`, `NoteSheet.kt`, `VoiceFailureDialog.kt` y `strings.xml`.

```kotlin
// SeriesRepository
data class BookInLibrary(val series: ShelfSeries, val volume: ShelfVolume)
fun observeBook(bookUri: String): Flow<BookInLibrary?>   // null si no está en la biblioteca

// ReaderUiState.Reading gana
val inLibrary: BookInLibrary? = null
```

- La barra superior lleva la faja con el número, la serie y el capítulo. Sin número, solo la serie; fuera de la biblioteca, el título del libro.
- Abajo: Índice, Apariencia y Escuchar, con sus iconos. La barra de porciones llega en la tarea 8; mientras tanto sigue la actual.
- La voz, las notas y sus avisos cambian de colores y letras, no de comportamiento.

- [ ] Pruebas de `observeBook`: encuentra el tomo por la dirección actual y por una anterior; da `null` con un archivo suelto; avisa si cambia la portada
- [ ] Prueba del ViewModel: `inLibrary` llega sin volver a abrir el libro
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] En el celular: claro, oscuro, portada sin color y barra de voz encendida, comparados con los mockups
- [ ] Commit: `feat: dar al lector los colores de la obra`

## Tarea 5: apariencia

**Archivos:**

- `data`: crear `reading/ReaderSettingsRepository.kt` y su prueba; cambiar `di/DataModule.kt`.
- `reader`: crear `AppearanceSheet.kt`, `ReaderPreferences.kt` y sus pruebas; cambiar `EpubPages.kt`, `ReaderViewModel.kt`, `ReaderScreen.kt` y `strings.xml`.
- `reader/src/main/assets/fonts/`: Noto Serif y Atkinson Hyperlegible, con sus licencias OFL.

```kotlin
enum class ReaderFont { ORIGINAL, SERIF, SANS, LEGIBLE }
enum class PageBackground { LIGHT, DARK, TINTA, VOLUME }
data class ReaderSettings(
    val font: ReaderFont = ReaderFont.ORIGINAL,
    val fontSize: Int = 100,          // 70..200, de 10 en 10
    val lineHeight: Float? = null,    // 1.2..2.0, de 0.1 en 0.1; null es "Original"
    val margins: Int = 100,           // 50..200, de 25 en 25
    val background: PageBackground = PageBackground.LIGHT,
    val scroll: Boolean = false
) {
    val isTextChanged: Boolean
    fun withOriginalText(): ReaderSettings   // conserva background y scroll
}
class ReaderSettingsRepository {
    val settings: Flow<ReaderSettings>
    suspend fun update(change: (ReaderSettings) -> ReaderSettings)
}

// ReaderPreferences.kt
internal fun ReaderSettings.toEpubPreferences(palette: BookPalette?): EpubPreferences
```

| Fondo  | Página              | Texto                 |
| ------ | ------------------- | --------------------- |
| Claro  | `FFFFFF`            | `1B1C20`              |
| Oscuro | `121212`            | `D9D9D9`              |
| Tinta  | `E6ECF4`            | `2B2F3E`              |
| Tomo   | `page` de la paleta | `onPage` de la paleta |

- `publisherStyles` es `false` solo si `lineHeight` no es `null`: Readium exige desactivarlo para cambiarlo.
- Con `VOLUME` y sin paleta se usa Claro, sin perder lo elegido.
- "Sans" es `FontFamily.SANS_SERIF`. Las otras dos se declaran con `addFontFamilyDeclaration` y `servedAssets`.
- Las fuentes salen de `github.com/google/fonts` (`ofl/notoserif` y `ofl/atkinsonhyperlegible`), en normal, negrita y cursiva, recortadas al latín con sus tildes.

- [ ] Pruebas del repositorio: valores por defecto, se conservan al reabrir, y un valor guardado que ya no existe vale como el de por defecto
- [ ] Pruebas de `toEpubPreferences`: sin cambios respeta el libro; `lineHeight = 1.5f` da `publisherStyles = false`; 120 da `fontSize = 1.2`; `imageFilter` siempre es `null`; `VOLUME` sin paleta da `FFFFFF`
- [ ] Prueba de la hoja: "Restablecer texto" solo aparece con el texto cambiado, y "Tomo" solo con paleta
- [ ] Verlas fallar, escribir el código y verlas pasar. Los cambios llegan con `submitPreferences`, sin crear otra vez el fragment
- [ ] Cascada, según lo decidido en la tarea 1
- [ ] En el celular: cada ajuste conserva el punto de lectura; girar el celular y cerrar la app desde Android también (caso 2); las ilustraciones se ven igual en los cuatro fondos
- [ ] Commit: `feat: elegir la apariencia del texto y la lectura en cascada`

## Tarea 6: ilustraciones

**Archivos (`reader`):** crear `BookIllustrations.kt`, `IllustrationZoom.kt`, `IllustrationViewer.kt` y sus pruebas; cambiar `EpubPages.kt`, `ReaderScreen.kt`, `ReaderViewModel.kt` y `strings.xml`.

```kotlin
data class Illustration(val href: Url, val description: String?, val width: Int, val height: Int) {
    val isWide: Boolean get() = width > height
}
/** Las del libro, en orden y sin repetir. Lado corto de 200 puntos o más. */
internal suspend fun Publication.illustrations(): List<Illustration>
/** Lado largo de 4096 puntos como mucho. `null` si no se puede abrir. */
internal suspend fun Publication.loadIllustration(href: Url): Bitmap?
internal fun viewerBackground(colors: List<CoverColor>): Int   // luminancia de 0,02 como mucho

/** Cuentas del zoom, sin dibujar nada. */
@Stable internal class IllustrationZoom(container: Size, image: Size, rotated: Boolean) {
    val scale: Float              // 1..5
    val offset: Offset
    val visiblePart: Rect         // de 0 a 1, para el recuadro de la miniatura
    fun zoomBy(factor: Float, around: Offset)
    fun toggle(around: Offset)    // doble toque: 1 o 2,5
    fun panBy(delta: Offset): Offset      // lo que no se pudo mover pasa a la siguiente ilustración
    fun centerOn(point: Offset)           // de 0 a 1, desde la miniatura
}
```

- El toque se reconoce con `TapEvent.targetElement?.content as? Content.ImageElement`. Va antes que los bordes en la lista de escuchas.
- Se buscan `img` y `svg image` con Jsoup, una sola vez por libro y fuera del hilo principal.
- El visor es una capa sobre el lector, como el índice: la página no se mueve al cerrarlo. Se recuerda cuál se veía con `rememberSaveable`.

- [ ] Pruebas de `illustrations`: orden del libro, sin repetidas, `svg image` incluido, menores de 200 fuera, una imagen dañada no rompe la lista, libro sin ninguna
- [ ] Pruebas de `loadIllustration`: una de 5953 por 8419 sale con 4096 de alto o menos y un color de muestra idéntico; una dañada da `null`
- [ ] Pruebas de `IllustrationZoom`: no se sale de los bordes, `visiblePart` girada y sin girar, `panBy` devuelve lo sobrante, `centerOn`
- [ ] Prueba del visor: con una ilustración que no se abre lo dice y deja pasar a la siguiente (caso 3); dice "12 de 38"; el botón endereza la girada
- [ ] Prueba de `viewerBackground`: el blanco sobre él llega a 4,5 con cualquier color
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] En el celular, con el EPUB de `tmp/`: las 38 en orden, las horizontales giradas, las dos más grandes con zoom, y la memoria con `adb shell dumpsys meminfo app.raccoontail.prueba` antes y después de pasarlas todas
- [ ] Commit: `feat: ver las ilustraciones a pantalla completa`

## Tarea 7: marcadores e índice

**Archivos:**

- `data`: crear `reading/BookmarkRepository.kt` y su prueba; cambiar `database/BookmarkDao.kt`.
- `reader`: crear `VisiblePage.kt` y su prueba, y `BookmarksList.kt`; cambiar `TableOfContentsScreen.kt`, `ReaderViewModel.kt` y su prueba, `EpubPages.kt`, `ReaderScreen.kt` y `strings.xml`.

```kotlin
data class Bookmark(val id: Long, val locator: Locator, val label: String?, val createdAt: Instant)
class BookmarkRepository {
    fun observe(bookUri: String): Flow<List<Bookmark>>          // en el orden del libro
    suspend fun add(bookUri: String, locator: Locator, label: String?)
    suspend fun remove(bookmarks: List<Bookmark>)
    suspend fun restore(bookUri: String, bookmarks: List<Bookmark>)     // "Deshacer"
}

/** Lo que se ve ahora mismo de un archivo interno del libro. */
internal data class VisiblePage(val href: Url, val index: Int, val total: Int) {
    fun contains(locator: Locator): Boolean   // floor(progression * total + 0.001) == index
}
```

- `label` es el inicio de la primera frase visible, de 80 letras como mucho, sin cortar palabras. Sale de `firstVisibleParagraph()`.
- Desmarcar quita todos los marcadores que caen en la página: con la letra más pequeña puede haber varios.

- [ ] Pruebas del repositorio: agregar, orden del libro, quitar y restaurar con la misma fecha, cada archivo con los suyos, y un archivo suelto también puede tener
- [ ] Pruebas de `VisiblePage`: primera y última página, misma marca con 10 y con 25 páginas, otro archivo interno
- [ ] Pruebas del ViewModel: marcar, desmarcar dos de una vez, deshacer
- [ ] Prueba de la pantalla: pestañas, lista, vacío con su explicación, y "Estás aquí" en el capítulo actual
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] La cinta de una página marcada se ve también sin controles, y ahí no se puede tocar: el toque sigue siendo de la página
- [ ] En el celular: marcar, cambiar la letra a 200 % y comprobar que la cinta sigue en su texto
- [ ] Commit: `feat: marcar páginas y verlas en el índice`

## Tarea 8: barra de progreso y volver

**Archivos (`reader`):** crear `BookSections.kt`, `SectionBar.kt`, `ReturnMark.kt` y las pruebas de los dos primeros; cambiar `ReaderBars.kt`, `ReaderScreen.kt`, `ReaderViewModel.kt` y su prueba, `TableOfContentsScreen.kt` y `strings.xml`.

```kotlin
/** @property title es `null` en lo que va antes de la primera entrada del índice. */
internal data class BookSection(val title: String?, val level: Int, val start: Float, val end: Float)
internal fun bookSections(toc: List<TocEntry>, positionsPerFile: List<Int>): List<BookSection>
/** Porciones de nivel 0; las seguidas menores que [smallest] se juntan. */
internal fun segments(sections: List<BookSection>, smallest: Float): List<ClosedFloatingPointRange<Float>>
internal fun List<BookSection>.titleAt(progress: Float): String?   // la más profunda

// ReaderViewModel
suspend fun locatorAt(progress: Float): Locator?   // publication.locateProgression
fun onReturnDismissed()
```

- `positionsPerFile` sale de `publication.positionsByReadingOrder()`.
- Varias entradas del índice en el mismo archivo cuentan como una, la primera, igual que en `currentEntryIndex`.
- `smallest` equivale a 6 dp; la separación es de 3 dp.
- El porcentaje del índice es el `start` de cada parte.

- [ ] Pruebas de `bookSections`: reparto según las posiciones, texto antes de la primera entrada, dos entradas en un archivo, sin índice da una sola parte de 0 a 1
- [ ] Pruebas de `segments`: cubren de 0 a 1 sin huecos, juntan tres cortas seguidas, una corta al final se une a la anterior
- [ ] Prueba de `SectionBar`: al arrastrar avisa del punto y salta solo al soltar; con TalkBack sube y baja un 1 %
- [ ] Prueba del ViewModel: el salto recuerda dónde se estaba, y `onReturnDismissed` lo olvida también al reabrir
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] En el celular, con Makeine: se distinguen las porciones
- [ ] Commit: `feat: mostrar las partes del libro en la barra de progreso`

**Punto de corte:** si la sesión no da para más, se termina aquí y las tareas 9 y 10 van a su propio issue.

## Tarea 9: elegir archivo y fin del tomo

**Archivos:**

- `reader`: crear `EndDetector.kt` y su prueba; cambiar `EpubPages.kt`, `ReaderScreen.kt`, `ReaderBars.kt`.
- `app`: crear `ending/EndOfVolumeScreen.kt`, `ending/EndOfVolumeViewModel.kt` y sus pruebas; cambiar `volume/VolumeDialogs.kt`, `navigation/Routes.kt`, `navigation/BackStack.kt` y su prueba, `RaccoonTailApp.kt` y `strings.xml`.

```kotlin
// ReaderScreen gana
onVolumeEnd: (volumeId: Long) -> Unit,
onChooseFile: (ShelfVolume) -> Unit,
onIdentify: (volumeId: Long) -> Unit

/** Decide si un gesto en la última página quiere seguir adelante. */
internal class EndDetector(val rightToLeft: Boolean, val scroll: Boolean) {
    var isAtEnd: Boolean
    fun onDragEnd(offset: PointF): Boolean   // más de 48 dp hacia delante
    fun onTap(x: Float, width: Float): Boolean   // borde de avanzar
}

// Routes.kt
@Serializable data class EndOfVolumeRoute(val volumeId: Long) : NavKey

// EndOfVolumeViewModel
data class EndOfVolumeState(val series: ShelfSeries, val volume: ShelfVolume, val next: ShelfVolume?) {
    val isFinished: Boolean   // volume.status == FINISHED
}
fun markFinished()
```

- `openInsteadOfCurrentBook` quita también `EndOfVolumeRoute`. `bookToOpen` pasa a usarla: solo hay un lector abierto a la vez.
- El hueco "Aún no tienes el tomo 3" sale con tomos enteros. Tras un 1,5 se propone el 2.
- La ficha de cada archivo muestra las letras del idioma ("ES") y su nombre; con dos del mismo idioma, el nombre del archivo.

- [ ] Pruebas de `EndDetector`: solo en la última página, avanza y no retrocede, de derecha a izquierda al revés, en cascada hacia arriba
- [ ] Pruebas del ViewModel del lector: tras un salto a la última página no se termina (caso 4)
- [ ] Pruebas de la pantalla: los cuatro casos del diseño (con siguiente, sin él, solo ojeado, sin número) con su título y sus botones
- [ ] Pruebas del historial: "Empezar tomo 3" deja solo el lector nuevo sobre lo que había; atrás desde el fin vuelve a la última página
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] En el celular: terminar un tomo, y cambiar de archivo desde el lector
- [ ] Commit: `feat: mostrar el fin del tomo y el que sigue`

## Tarea 10: quitar de la biblioteca

**Archivos:**

- `data`: crear `series/RemoveSeriesRepository.kt` y su prueba; cambiar `reading/ReadingPositionRepository.kt` y su prueba, y en `database/`, `SeriesDao.kt`, `BookFileDao.kt`, `BookmarkDao.kt` y `ReadingProgressDao.kt`.
- `voice`: cambiar quien guarda la posición (`VoiceProgressSaver`) y su prueba.
- `app`: crear `series/RemoveSeriesDialog.kt` y su prueba; cambiar `series/SeriesScreen.kt`, `volume/VolumeActionsViewModel.kt` y su prueba, `volume/VolumeMessages.kt`, `ignored/IgnoredFilesScreen.kt` y `strings.xml`.

```kotlin
class RemoveSeriesRepository {
    /** Todo o nada. Devuelve `false` si la serie ya no estaba. */
    suspend fun remove(seriesId: Long): Boolean
}
// VolumeActionsViewModel
fun removeSeries(series: ShelfSeries, onRemoved: () -> Unit)
// VolumeMessage gana SeriesRemoved y SeriesNotRemoved, sin "Deshacer"
```

- En una transacción: archivos a `REMOVED_FROM_LIBRARY` y revisión a `IGNORED`; progreso y marcadores borrados; serie borrada, que arrastra sus tomos y títulos. Las imágenes del usuario se borran después, cuando la base ya terminó.
- Si la voz lee uno de sus archivos: `stop()` y esperar a que `voice.state` quede sin libro, 2 segundos como mucho, antes de quitar.
- `ReadingPositionRepository` gana `suspend fun saveVoicePosition(bookUri: String, locator: Locator)`, que usa el servicio de voz. No guarda si el archivo tiene `REMOVED_FROM_LIBRARY` y no tiene progreso: cierra el paso a un guardado tardío. `savePosition`, el del lector, no cambia: un libro quitado que se abre con "Abrir con" sí recuerda su página, y desde ahí también con la voz.

- [ ] Pruebas del repositorio: borra lo suyo y no toca otra serie; conserva los archivos con su motivo; un fallo a mitad no borra nada; recuperar uno lo deja en revisión, sin progreso ni marcadores
- [ ] Pruebas: un `saveVoicePosition` después de quitar no crea progreso (caso 1); tras abrir el libro quitado en el lector, sí guarda
- [ ] Pruebas del ViewModel: detiene la voz solo si lee esa serie, y avisa si no se pudo
- [ ] Prueba del diálogo: el número de tomos, con su plural, y los botones "Cancelar" y "Quitar"
- [ ] Verlas fallar, escribir el código y verlas pasar
- [ ] En el celular, con la copia de prueba: quitar una serie mientras suena la voz, y recuperar uno de sus archivos
- [ ] Commit: `feat: quitar una serie de la biblioteca`

## Tarea 11: comprobación y documentos

- [ ] `./gradlew spotlessCheck build` pasa
- [ ] En el celular, con una light novel real: las ilustraciones se ven completas y con sus colores. Repasar con TalkBack, con la letra al 200 % y con "reducir movimiento"
- [ ] Actualizar `CHANGELOG.md`, `docs/interfaz-y-navegacion.md`, `docs/formatos-de-archivo.md`, `docs/arquitectura.md` (módulo `design` y versión 6 de la base), los wireframes y `apps/android/README.md`
- [ ] Revisar todos los cambios de la rama con la skill `superpowers:requesting-code-review`
- [ ] El usuario instala la versión final y da el visto bueno
- [ ] Commit: `docs: actualizar las decisiones tras el lector completo`
- [ ] Proponer el merge local a `develop`, el push y el comentario del issue 9, cada uno con su permiso
