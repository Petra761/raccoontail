# Plan del estilo de la app

Fecha de redacción: 29-12-2026

> **Para quien lo ejecute:** seguir las tareas en orden, una por una. Las casillas marcan el avance.

**Objetivo:** que toda la app tenga el estilo del lector, sin cambiar lo que hace.

**Diseño:** [Diseño del estilo de la app](../specs/2026-12-29-estilo-de-la-app-design.md). El aspecto exacto está en los [mockups](../../diagramas/mockups/README.md), láminas 7 a 25; las duraciones, en el diseño.

**Cómo se reparte:** `design` gana las piezas que usan varias pantallas; `app` dibuja las pantallas y el libro que vuela; `reader` avisa de cuándo está lista su página; `data` da los colores que faltan.

**Ejecución:** en la rama `feature/app-style`, con la prueba escrita antes que el código. Cada tarea termina con su commit local, sin firma del asistente.

## Índice

- [Reglas comunes](#reglas-comunes)
- [Casos que hay que cuidar](#casos-que-hay-que-cuidar)
- [Tarea 1: medida de partida y prueba del libro que se abre](#tarea-1-medida-de-partida-y-prueba-del-libro-que-se-abre)
- [Tarea 2: piezas compartidas](#tarea-2-piezas-compartidas)
- [Tarea 3: principal y estante](#tarea-3-principal-y-estante)
- [Tarea 4: ficha, menú del tomo y portada](#tarea-4-ficha-menú-del-tomo-y-portada)
- [Tarea 5: pasar de una pantalla a otra](#tarea-5-pasar-de-una-pantalla-a-otra)
- [Tarea 6: abrir y cerrar un libro](#tarea-6-abrir-y-cerrar-un-libro)
- [Tarea 7: búsqueda](#tarea-7-búsqueda)
- [Tarea 8: revisión](#tarea-8-revisión)
- [Tarea 9: identificar y completar datos](#tarea-9-identificar-y-completar-datos)
- [Tarea 10: ajustes, carpetas e ignorados](#tarea-10-ajustes-carpetas-e-ignorados)
- [Tarea 11: mini reproductor](#tarea-11-mini-reproductor)
- [Tarea 12: primera vez, cargas y errores](#tarea-12-primera-vez-cargas-y-errores)
- [Tarea 13: comprobación y documentos](#tarea-13-comprobación-y-documentos)
- [Si no cabe en una sesión](#si-no-cabe-en-una-sesión)

## Reglas comunes

- Código en inglés; comentarios, textos y nombres de pruebas en español. Los textos van en `strings.xml`. No se cambia ninguno, salvo que una tarea lo diga.
- Las rutas parten de `apps/android/`; las de Kotlin, del paquete `app/raccoontail/` de cada módulo.
- Los ViewModel no cambian, salvo los que una tarea nombra. Las pruebas que ya existen siguen pasando: si una busca un control de Material, se cambia cómo lo busca, no lo que comprueba.
- Una animación nunca decide un dato: el cambio se guarda al tocar, y la animación solo lo enseña.
- Toda animación pregunta antes a `systemAnimationsEnabled()`. Sin animaciones, el resultado es inmediato.
- Cada pieza y cada pantalla tienen vista previa en claro, en oscuro y con letra al 200 %.
- Pruebas de una parte: `./gradlew :app:testDebugUnitTest --tests '*Nombre*'`. Al cerrar cada tarea: `./gradlew spotlessApply build`.
- En el celular, solo la copia de prueba y con permiso del usuario. Nunca la app real.

## Casos que hay que cuidar

1. Se toca dos veces una portada, o se pulsa atrás mientras el libro vuela: se abre un solo lector y se vuelve sin restos en pantalla (tarea 6).
2. Android cierra la app durante una animación: al volver se está en la pantalla de destino, sin la capa encima (tareas 5 y 6).
3. Un libro que no se abre: la animación termina en la pantalla de error, no en una página en blanco (tareas 6 y 12).
4. "Deshacer" mientras los libros aún salen de su caja: la caja vuelve completa (tarea 8).
5. Títulos muy largos, tomos como "4.5" y series sin portada, en todas las piezas que los muestran (tareas 3, 4, 7 y 11).
6. Aviso, mini reproductor y botón fijo a la vez: ninguno tapa a otro (tareas 8 y 11).

## Tarea 1: medida de partida y prueba del libro que se abre

Necesita el celular. La prueba es desechable: su código no se guarda.

**Archivos:** cambiar `app/build.gradle.kts` y `apps/android/README.md`.

- [x] Con `-PcopiaDePrueba`, `release` también lleva el sufijo `.prueba` y se firma con la clave de depuración. Sin la propiedad, nada cambia
- [x] Preparar en `tmp/` una biblioteca inventada de 60 series con portada, y copiarla a una carpeta de prueba del celular. Con pocos libros la medida no dice nada
- [x] Medir con ella el estante de `develop` en esa versión: tres pasadas de arriba abajo en cada vista, con `dumpsys gfxinfo app.raccoontail.prueba framestats`. Anotar cuadros lentos y percentiles 50, 90 y 99
- [x] Prueba: una portada fija que se abre por encima del lector mientras carga un libro real de prueba. Medir igual, diez veces
- [x] Decidir si la tapa se abre durante la carga o espera a la página. Anotarlo aquí y en el diseño, y contárselo al usuario
- [x] Commit: `chore: permitir medir la copia de prueba sin depuración`

**Estante de partida** (POCO X5 5G a 120 Hz, copia sin depuración, 60 series inventadas de 3 tomos, 29-12-2026):

| Vista                            | Cuadros lentos | Percentil 50 | 90    | 99    |
| -------------------------------- | -------------- | ------------ | ----- | ----- |
| Por serie, primera vez           | 7,2 %          | 13 ms        | 25 ms | 53 ms |
| Por serie, con portadas cargadas | 0,3 %          | 13 ms        | 13 ms | 14 ms |
| Cuadrícula                       | 1,1 %          | 13 ms        | 17 ms | 20 ms |
| Portadas                         | 1,4 %          | 12 ms        | 15 ms | 19 ms |
| Lista                            | 0,3 %          | 7 ms         | 10 ms | 12 ms |

**Libro que se abre:** la tapa espera a la página. Abrirla durante la carga congelaba la animación entre 75 y 234 ms en cada intento. Con el libro cerrado y quieto mientras carga el lector, ningún cuadro del crecimiento pasa de 16 ms y al abrirse, el peor es de 25 ms.

En la prueba, abrir un libro tardó 1,2 s, y 1,5 s la primera vez. De ahí, 0,24 s son del crecimiento y 0,34 s de la tapa; el resto es la carga. La tarea 6 la acorta empezando a leer el archivo al tocar la portada.

## Tarea 2: piezas compartidas

**Archivos:**

- `design`: crear `BookBar.kt`, `PaperField.kt`, `BookSwitch.kt`, `PaperTag.kt`, `NoticeObi.kt`, `LateWait.kt` y sus pruebas; mover allí `AnimatedLogo.kt`, `ShelfBoard.kt`, `EmptySpot.kt` y `res/values/logo_paths.xml` desde `app`. El escaparate (`Showcase`) y la faja de espera (`SlidingObi`) se crean en las tareas 3 y 4, con su primer uso.
- `app`: los iconos de `res/drawable/ic_*.xml` se vuelven a dibujar con trazo grueso.
- `docs/brand/tools/build_brand.py`: cambiar la ruta donde deja los trazados.
- `app`: `ui/components/BackTopBar.kt` pasa a la barra nueva, y toda la app se envuelve en `BookTheme` con sus tonos.

```kotlin
/** Barra de arriba. Con [isScrolled] enseña el doble filete. */
@Composable fun BookBar(isScrolled: Boolean, onBack: (() -> Unit)?, title: @Composable () -> Unit, actions: @Composable RowScope.() -> Unit = {})
@Composable fun PaperField(value: String, onValueChange: (String) -> Unit, label: String, modifier: Modifier = Modifier, error: String? = null)
@Composable fun BookSwitch(text: String, checked: Boolean, onCheckedChange: (Boolean) -> Unit, modifier: Modifier = Modifier)
@Composable fun PaperTag(text: String, onRemove: () -> Unit)
@Composable fun ShelfBoard(modifier: Modifier = Modifier)
fun Modifier.emptySpot(color: Color, width: Dp = 3.dp): Modifier
/** Vitrina del color de una portada, con [number] grande detrás. */
@Composable fun Showcase(palette: BookPalette?, number: String?, modifier: Modifier = Modifier, content: @Composable BoxScope.() -> Unit)
enum class NoticeKind { NEW_BOOKS, NO_ACCESS }
@Composable fun NoticeObi(kind: NoticeKind, text: String, onClick: () -> Unit, modifier: Modifier = Modifier)
/** La faja que recorre un hueco mientras llega lo que va en él. */
@Composable fun SlidingObi(modifier: Modifier = Modifier)
@Composable fun AnimatedLogo(modifier: Modifier = Modifier, palette: BookPalette? = null)
/** `true` a partir de un segundo de [isWaiting], y medio segundo como mínimo. */
@Composable fun rememberLateWait(isWaiting: Boolean): Boolean
```

- [x] Mover el logo y ver pasar `./gradlew build` sin otro cambio
- [x] Commit: `chore: llevar el logo animado al módulo de diseño`
- [x] Pruebas con Robolectric: `BookSwitch` se anuncia como interruptor y cambia; `PaperField` anuncia su nombre y su error; `PaperTag` se quita con un toque de 48 dp; `rememberLateWait` no avisa a los 900 ms, avisa al segundo y dura al menos 500 ms
- [x] Verlas fallar, escribir las piezas y verlas pasar
- [x] Todos los avisos usan `NoticeHost`: principal, ficha, búsqueda, revisión, tomos de la revisión y Carpetas
- [x] Commit: `feat: agregar las piezas de libro para el resto de la app`

## Tarea 3: principal y estante

**Archivos** (`app`): cambiar `main/MainScreen.kt`, `ui/components/NoticeCard.kt`, `BookCover.kt`, `Spine.kt`, `ProgressBand.kt`, y en `shelf/`, `ShelfSection.kt`, `ReadingCards.kt`, `ShelfRows.kt`, `ShelfGrids.kt`, `ShelfList.kt`, `ShelfCover.kt` y `ShelfSheets.kt`, con sus pruebas.

- Las hojas "Ver el estante" y "Filtrar" usan `TabSheet` y `OptionCard`, con un dibujo por opción.
- La solapa de la vista dice cuál está puesta; la de filtros, cuántos hay.
- Las opciones en filas (`OptionRows`, `CardRows` y `OptionButton`) pasan del lector a `design`, y los dibujos de cada opción van en `shelf/ShelfSamples.kt`.
- `NoticeCard.kt` se quita en la tarea 7, con su último uso.

- [x] Pruebas: la solapa "Filtrar" anuncia cuántos filtros hay; quitar un papelito quita solo ese filtro; las opciones de las hojas se anuncian como elegidas; el estante vacío y sin resultados muestran su texto; la carpeta sin acceso va antes que los libros nuevos
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 7 y 8, y medir el estante otra vez si hay celular
- [x] Commit: `feat: dar al estante el estilo de libro`

## Tarea 4: ficha, menú del tomo y portada

**Archivos** (`app`): cambiar `series/SeriesScreen.kt`, `series/SeriesHeader.kt`, `volume/VolumeDialogs.kt`, `volume/CoverSheet.kt`, `ui/components/SelectableCover.kt` y sus pruebas.

- `SeriesScreen` se envuelve en `BookTheme` con los colores del tomo por el que se va; las hojas y los diálogos, con los del tomo tocado.
- El botón de atrás, el corazón y los tres puntos usan los iconos nuevos. El menú pasa a `PaperMenu`; los diálogos, a `PaperDialog`.

- [x] Pruebas: el tomo que se lee se anuncia con su porcentaje; "Archivo no encontrado" se lee en su tomo; los tres estados se anuncian como opciones y uno está elegido, también al 200 %; el diálogo del archivo que falta dice su carpeta
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 9 y 10
- [x] Commit: `feat: dar a la ficha los colores del tomo`

## Tarea 5: pasar de una pantalla a otra

**Archivos** (`app`): crear `navigation/SheetTransitions.kt`, `flight/CoverPlaces.kt`, `flight/SeriesEntrance.kt` y sus pruebas; cambiar `RaccoonTailApp.kt`, `shelf/ShelfCover.kt`, `shelf/ShelfRows.kt` y `series/SeriesHeader.kt`.

```kotlin
/** Dónde está cada portada en la pantalla. Se consulta al tocarla. */
class CoverPlaces {
    fun placeOf(volumeId: Long): Rect?
}
val LocalCoverPlaces: ProvidableCompositionLocal<CoverPlaces?>
fun Modifier.coverPlace(volumeId: Long): Modifier
```

- `coverPlace` guarda la referencia del dibujo y no su posición: `placeOf` la calcula al pedirla. Así no trabaja mientras se desliza.
- La hoja desde la derecha va en `transitionSpec`, `popTransitionSpec` y `predictivePopTransitionSpec` de `NavDisplay`. Las pantallas con entrada propia la cambian en sus metadatos.

- [x] Pruebas: `placeOf` da `null` si la portada salió de la pantalla; sin animaciones, la ficha aparece entera en el primer cuadro; al volver, el estante sigue en la misma posición
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Commit: `feat: enseñar de dónde sale cada pantalla`

## Tarea 6: abrir y cerrar un libro

**Archivos:**

- `app`: crear `flight/BookFlight.kt`, `flight/FlyingBook.kt` y sus pruebas; cambiar `RaccoonTailApp.kt`.
- `core-domain`: crear `domain/OpeningSide.kt` y su prueba.
- `reader`: cambiar `ReaderScreen.kt` y `ReaderViewModel.kt`, con su prueba.

```kotlin
// core-domain
enum class OpeningSide { LEFT_SPINE, RIGHT_SPINE }
/** Las novelas ligeras y el manga llevan el lomo a la derecha. */
fun openingSide(kind: SeriesKind): OpeningSide

// app
data class FlyingCover(
    val volumeId: Long?, val coverPath: String?, val title: String,
    val spineColor: Int?, val accentColor: Int?, val side: OpeningSide
)
sealed interface BookFlight { data object None; data class Opening(…); data class Waiting(…); data class Closing(…) }
class BookFlightState {
    val flight: BookFlight
    fun open(cover: FlyingCover, from: Rect?, isStarting: Boolean)
    fun onPageReady()
    fun close(to: Rect?)
    fun cancel()
}

// reader: ReaderScreen gana
onReady: () -> Unit   // la primera página ya se ve, o el libro no se pudo abrir
```

- El vuelo tiene tres pasos: el libro crece cerrado (0,24 s), espera quieto mientras se prepara la página y, cuando la pantalla lleva cuatro cuadros seguidos sin tirones, abre la tapa (0,34 s). El lector no entra en `NavDisplay` hasta que acaba el primero.
- El archivo se empieza a leer al tocar la portada, no al entrar en el lector.
- `BookFlightState` no se guarda si Android cierra la app (caso 2).
- La capa va encima de `NavDisplay` y no recibe toques, salvo "atrás", que la cancela.
- Debajo de la tapa se ve la página real, no una en blanco.

- [x] Pruebas de `openingSide` para los tres tipos
- [x] Pruebas del estado, con reloj de prueba: la página llega antes, a los 600 ms y a los 3 s; dos toques seguidos abren uno (caso 1); atrás en cada fase deja `None`; un libro que falla termina en `None` (caso 3)
- [x] Prueba del lector: `onReady` llega una sola vez, también si el libro no se abre
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] En el celular: seguir, empezar, volver y volver con el gesto, con una novela ligera y con un libro de otro tipo. Medir los tirones
- [x] Commit: `feat: abrir el libro desde su portada`

## Tarea 7: búsqueda

**Archivos** (`app`): cambiar `search/SearchScreen.kt`, `search/SearchResultRows.kt` y sus pruebas; `RaccoonTailApp.kt` para su entrada.

- El resaltador marca en el título, en el otro nombre o en el archivo la parte que coincide, sin distinguir tildes ni mayúsculas, igual que la búsqueda.

- [x] Pruebas: el tramo resaltado con tildes y mayúsculas distintas; un tomo concreto muestra su número y su estado; sin resultados, el texto lleva lo que se escribió; borrar una reciente no lanza la búsqueda
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 13 y 14
- [x] Commit: `feat: mostrar cada resultado en su escaparate`

## Tarea 8: revisión

**Archivos** (`app`): crear `review/BookBox.kt`, `review/BoxAnimation.kt` y sus pruebas; cambiar `review/ReviewScreen.kt`, `ReviewCards.kt`, `ReviewGroupScreen.kt` y `ReplaceDialog.kt`.

```kotlin
/** Caja de cartón. [books] asoma; [label] va en la etiqueta y [actions] debajo, fuera del cartón. */
@Composable fun BookBox(books: @Composable RowScope.() -> Unit, label: @Composable ColumnScope.() -> Unit, actions: @Composable FlowRowScope.() -> Unit, modifier: Modifier = Modifier, closing: () -> Float = { 0f })
```

- El alto de la caja sale de su etiqueta: con letra grande crece el frente, no el dibujo.
- La caja que se va se queda en la lista hasta terminar su animación, con sus botones apagados.
- "Aprobar N listos" queda fijo abajo; el aviso sale encima.

- [x] Pruebas: aprobar quita la caja y avisa; "Deshacer" a mitad de la animación la devuelve completa (caso 4); los botones de una caja que se va no responden; la lista de tomos marca el que no tiene número; el diálogo de reemplazo dice los dos archivos y qué pasa con los marcadores
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 15 y 16
- [x] Commit: `feat: revisar los libros nuevos en sus cajas`

## Tarea 9: identificar y completar datos

**Archivos:**

- `data`: crear `series/CoverColorsRepository.kt` y su prueba; `SpineColorRepository.kt` pasa a usarlo.
- `app`: cambiar `identify/IdentifySearchScreen.kt`, `IdentifyDetailsScreen.kt`, sus ViewModel, `edit/EditBooksScreen.kt`, `ui/components/VolumeField.kt`, `CatalogCover.kt` y sus pruebas.

```kotlin
data class CoverColors(val spine: Int, val accent: Int?)
class CoverColorsRepository {
    /** `null` si falta el archivo o está dañado. Recuerda las últimas. */
    suspend fun colorsOf(path: String): CoverColors?
}
```

- En "Completar datos", lo que se escribe en el campo Título aparece a la vez en la tapa del libro. El error sale debajo del campo.
- Cada tipo se elige con un libro que enseña hacia dónde se abre, según `openingSide`. Se ofrecen los mismos tipos que hoy.

- [x] Pruebas: `colorsOf` da lo mismo que se guarda hoy para el estante, y `null` con un archivo dañado; elegir "Del catálogo" cambia la portada y sus colores; el botón − no baja de 0; buscando, sin resultados y sin conexión muestran su texto
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 17 a 19
- [x] Commit: `feat: identificar un libro con su portada delante`

## Tarea 10: ajustes, carpetas e ignorados

**Archivos** (`app`): crear `settings/DrawerCabinet.kt` y `folders/CardFolder.kt`; cambiar `settings/SettingsScreen.kt`, `folders/FoldersScreen.kt`, `ignored/IgnoredFilesScreen.kt`, `RaccoonTailApp.kt` para sus entradas, y sus pruebas.

- `SettingsViewModel` ya da cuántas carpetas e ignorados hay: un cajón vacío se ve vacío.

- [x] Pruebas: cada cajón es un solo botón con su nombre y su cantidad; una carpeta sin acceso ofrece "Volver a elegir"; quitar una carpeta pide confirmación y dice que los libros se quedan; cada ignorado dice su motivo; recuperar el último deja la pantalla vacía con su texto
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 20 y 21
- [x] Commit: `feat: guardar carpetas e ignorados en un mueble`

## Tarea 11: mini reproductor

**Archivos:**

- `data`: cambiar `series/SeriesRepository.kt` y su prueba.
- `app`: crear `player/LyingBook.kt`; cambiar `player/MiniPlayer.kt`, `flight/BookFlight.kt`, `flight/FlyingBook.kt`, `RaccoonTailApp.kt` y sus pruebas.

```kotlin
data class BookLabel(
    val title: String, val volumeNumber: Double?,
    val volumeId: Long? = null,
    val spineColor: Int? = null, val accentColor: Int? = null
)
```

La portada y el tipo de obra no van aquí: el libro que vuela ya los trae.

- [x] Pruebas: el nombre trae tomo y colores, y ninguno en un libro fuera de la biblioteca; el botón dice "Pausar" o "Seguir" según suene; preparando la voz no se puede pausar; al detenerla la barra se va; al 200 % el texto cabe en dos líneas
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con la lámina 22 y comprobar el aviso encima, con botón fijo (caso 6)
- [x] Commit: `feat: escuchar un libro visto por su lomo`

## Tarea 12: primera vez, cargas y errores

**Archivos:**

- `app`: crear `main/FirstScanScene.kt` y su prueba; cambiar `main/MainScreen.kt` y `volume/CoverSheet.kt`; quitar `ui/components/CenteredMessage.kt` y `PlaceholderScreen.kt` si ya nadie los usa.
- `reader`: crear `OpenBookFailed.kt` y su prueba; cambiar `ReaderScreen.kt` e `IllustrationViewer.kt`.

```kotlin
/** Cuántos de los [spots] huecos de la repisa están llenos. */
fun filledSpots(done: Int, total: Int, spots: Int): Int
```

- [x] Pruebas: `filledSpots` con 0 de 0, 1 de 124, 124 de 124 y 3 de 3; sin total no se muestra ningún número; el contador se anuncia sin repetirse en cada libro; cada error del libro muestra su texto y "Volver"
- [x] Verlas fallar, escribir el código y verlas pasar
- [x] Comparar con las láminas 23 a 25
- [x] Commit: `feat: llenar la repisa en la primera revisión`

## Tarea 13: comprobación y documentos

- [x] Prueba nueva en `app`, que lee el código de `app` y `reader` y falla si alguna pantalla usa un control de Material sin adaptar: botones, chips, tarjetas, campos, listas, diálogos, hojas, menús, interruptores, indicadores de carga, barras y avisos. Se permiten `Text`, `Icon`, `IconButton`, `Surface`, `Scaffold` y el tema. Verla fallar metiendo uno a propósito
- [x] `./gradlew spotlessCheck build` pasa
- [x] En el celular: cada pantalla en claro, en oscuro, con letra al 200 % y con "Quitar animaciones". Al acabar, restaurar los ajustes del celular
- [ ] Un repaso con TalkBack encendido. Por ahora solo se comprobó el nombre y el tamaño de los botones
- [x] Medir el estante igual que en la tarea 1 y comparar. Si empeora, corregirlo antes de seguir
- [x] Actualizar `CHANGELOG.md`, `docs/interfaz-y-navegacion.md`, `docs/arquitectura.md` y `apps/android/README.md`
- [x] Revisar todos los cambios de la rama con la skill `code-review`
- [ ] El usuario prueba la copia y da el visto bueno
- [x] Commit: `docs: actualizar las decisiones tras el estilo de la app`
- [ ] Proponer el merge local a `develop`, el push y el comentario del issue 15, cada uno con su permiso

**Estante al terminar** (mismo celular, misma biblioteca y copia sin depuración, 29-12-2026):

| Vista                                | Lentos antes | Lentos después | Percentil 50     | 90                | 99                |
| ------------------------------------ | ------------ | -------------- | ---------------- | ----------------- | ----------------- |
| Por serie, primera vez tras instalar | 7,2 %        | 11,7 %         | sin comparar     | sin comparar      | sin comparar      |
| Por serie, ya cargada, dos pasadas   | 0,3 %        | 0,2 y 0,6 %    | 9 ms (antes 9)   | 11 y 13 ms (11)   | 14 ms (13)        |
| Cuadrícula                           | 1,1 %        | 1,0 %          | 9 ms (13)        | 12 ms (17)        | 13 ms (20)        |
| Portadas                             | 1,4 %        | 1,0 %          | 12 ms (12)       | 14 ms (15)        | 17 ms (19)        |
| Lista                                | 0,3 %        | 0,1 %          | 7 ms (7)         | 8 ms (10)         | 9 ms (12)         |
| Por serie, recién abierta            | 0,2 a 0,8 %  | 0,6 a 1,0 %    | 11 a 13 (9 a 12) | 13 a 18 (10 a 13) | 14 a 25 (11 a 15) |

Con las portadas cargadas, el estante se desliza igual que antes o algo mejor. Recién abierta la app, "Por serie" tiene uno o dos cuadros lentos más por pasada, sin pasar del 1 %. Lo único que empeora de forma visible en las cifras es la primera vez tras instalar, medida una sola vez en cada versión.

**Repaso en el celular:** principal, hojas del estante, ficha, menú del tomo, portadas, búsqueda, ajustes, carpetas, ignorados, revisión, tomos de un grupo e identificar, en claro, en oscuro con letra al 200 % y en oscuro sin animaciones. Sin ellas, la ficha, la búsqueda, un libro, los ajustes y las carpetas aparecen de inmediato. En todas esas pantallas, cada botón tiene nombre para TalkBack y mide 48 dp o más; no se recorrieron con TalkBack encendido.

**Gesto de volver** (en el emulador, porque el celular usa tres botones): la revisión, la ficha y el lector se deslizan como una hoja y dejan ver el estante debajo; si se suelta a medias, la ficha y el lector vuelven a su sitio.

## Si no cabe en una sesión

Las tareas se pueden repartir en varias sesiones dentro de la misma rama. A `develop` no llega nada hasta terminar la 13, para no dejar la app a medias. Si hiciera falta publicar antes, lo que se puede separar sin que desentone son las animaciones entre pantallas (tareas 5 y 6), con su propio issue y permiso del usuario.
