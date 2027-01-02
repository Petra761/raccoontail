# Android

Fecha de redacción: 21-12-2026

App nativa de Android de RaccoonTail, en Kotlin con Jetpack Compose. Las decisiones de cómo se organiza están en [Arquitectura](../../docs/arquitectura.md).

## Requisitos

- JDK 17. Si no está, Gradle lo descarga solo.
- Android SDK con la plataforma 37.2 (`android sdk install platforms/android-37.2`). Compose 1.13 pide compilar contra 37.1 o posterior.
- La variable `ANDROID_HOME` apuntando al SDK, o un `local.properties` con `sdk.dir`.

## Comandos

Desde esta carpeta:

| Comando                                    | Qué hace                                                                   |
| ------------------------------------------ | -------------------------------------------------------------------------- |
| `./gradlew build`                          | Compila todo, pasa Android Lint y ejecuta las pruebas                      |
| `./gradlew spotlessApply`                  | Da formato al código Kotlin y a los scripts de Gradle                      |
| `./gradlew spotlessCheck`                  | Solo revisa el formato, sin cambiar nada (lo usa el CI)                    |
| `./gradlew installDebug`                   | Instala la versión de depuración en el celular conectado                   |
| `./gradlew installDebug -PcopiaDePrueba`   | Instala "RaccoonTail prueba" junto a la app real, con su propia biblioteca |
| `./gradlew installRelease -PcopiaDePrueba` | Lo mismo, sin depuración: para medir la fluidez como la verá quien la use  |

## Estructura

```text
apps/android/
├── app/            pantallas, navegación y unión de todo (paquete app.raccoontail)
├── core-domain/    núcleo en Kotlin puro
├── core-catalog/   catálogos en Kotlin puro
├── data/           base de datos, ajustes, portadas y apertura de los EPUB
├── design/         tema, letras y piezas de libro que comparten las pantallas
├── folders/        carpetas vigiladas: permiso, revisión y huella
├── importing/      importación y cola de consultas
├── reader/         lector
├── voice/          voz en segundo plano
├── build-logic/    plugins de convención
└── gradle/         catálogo de versiones y wrapper de Gradle
```

`core-catalog` e `importing` todavía están vacíos, pero ya declaran de quién dependen según el diagrama de [Arquitectura](../../docs/arquitectura.md#quién-usa-a-quién).

## Cómo está armada la compilación

- **Catálogo de versiones** (`gradle/libs.versions.toml`): el único lugar donde se escriben versiones. Los módulos piden cada biblioteca por nombre, como `libs.androidx.compose.material3`.
- **Plugins de convención** (`build-logic/src/main/kotlin/`): reglas comunes que cada módulo aplica con una línea. Hay cinco:

| Plugin                            | Para qué módulos                                            | Qué configura                                         |
| --------------------------------- | ----------------------------------------------------------- | ----------------------------------------------------- |
| `raccoontail.jvm.library`         | `core-domain`, `core-catalog`                               | Kotlin puro, Java 17, Android Lint y formato          |
| `raccoontail.android.library`     | `data`, `design`, `folders`, `importing`, `reader`, `voice` | Versiones de Android, Java 17, lint y formato         |
| `raccoontail.android.application` | `app`                                                       | Lo mismo, más la versión para la que se prueba la app |
| `raccoontail.android.compose`     | `app`, `design`, `reader`                                   | Activa Compose y agrega sus bibliotecas base          |
| `raccoontail.android.hilt`        | `app`, `data`, `folders`, `reader`, `voice`                 | Activa Hilt, que entrega a cada pieza lo que necesita |

- Las versiones de Android están en `build-logic/src/main/kotlin/AndroidSdk.kt`: mínima 34 (Android 14), objetivo 37 y compilación 37.2.
- AGP 9 ya trae Kotlin incluido, por eso los módulos de Android no aplican el plugin `kotlin-android`.
- El proyecto raíz no aplica Spotless: con la caché de configuración de Gradle, su tarea hacía fallar a ktlint de forma intermitente. `build-logic/` se da formato a sí mismo y la raíz solo engancha esas tareas. Por eso `settings.gradle.kts` y `build.gradle.kts` de la raíz no se revisan solos.

## Tema e icono

- El tema, las letras y las piezas de libro están en el módulo `design`, para que `app` y `reader` usen los mismos.
- Los colores de `theme/Color.kt` salen de [la paleta de marca](../../docs/brand/colors/palette.json). Los tonos intermedios que Material 3 necesita y la paleta no trae (fondo de tarjetas, textos secundarios) son mezclas de esos colores.
- La app no usa los colores dinámicos de Android 12+, para verse siempre con su marca.
- Las capas del icono adaptable las genera el script de la marca: ver [Brand](../../docs/brand/README.md#icono-de-la-app-de-android).

## Piezas y animaciones

El diseño está en [Diseño del estilo de la app](../../docs/superpowers/specs/2026-12-29-estilo-de-la-app-design.md) y sus láminas, en [Mockups](../../docs/diagramas/mockups/README.md).

- Las pantallas no usan los botones, campos, menús, diálogos ni avisos de Material, sino las piezas de `design`: `ObiButton`, `PaperField`, `PaperMenu`, `PaperDialog`, `NoticeBand`... `OwnControlsTest`, en `app`, falla si se cuela uno.
- `BookTheme` da los colores: con la paleta de una portada, los de la obra; sin ella, los de la app.
- El libro que se abre lo mueve `BookFlightState` y lo dibuja `FlyingBook`, en una capa encima de toda la app (`flight/`). `CoverPlaces` sabe dónde está cada portada: lo averigua al tocarla, no mientras se desliza.
- Mientras la portada crece, `UpcomingBook`, del módulo `reader`, ya está abriendo el archivo. La tapa espera a que el lector avise de que su página se ve.
- La ficha (`SeriesEntrance`) y las pantallas con libros que vienen de otra, como identificar o las carpetas (`BooksEntrance`), tienen su propia entrada. Las demás entran como una hoja.
- **Al agregar una animación:** preguntar antes a `systemAnimationsEnabled()`, y guardar el cambio al tocar, no al terminar de moverse.

## Letras del estante

Los encabezados y los números usan [Dela Gothic One](https://github.com/syakuzen/DelaGothic), y los títulos de las obras, [Zen Kaku Gothic New](https://github.com/googlefonts/zen-kakugothic). El resto de la app usa la letra del sistema. Las licencias (OFL) están en `design/src/main/assets/licenses/`.

Los archivos de `design/src/main/res/font/` solo traen las letras latinas: pesan 60 KB en vez de 4,8 MB, y un título en japonés se ve con la letra del sistema. Se recortan con `pyftsubset`, de `fonttools`, a partir de los originales `ZenKakuGothicNew-Bold.ttf` y `DelaGothicOne-Regular.ttf`. Desde la carpeta donde estén los originales:

```bash
pyftsubset ZenKakuGothicNew-Bold.ttf --unicodes=U+0020-024F,U+1E00-1EFF,U+2010-2030,U+20AC --output-file=zen_kaku_gothic_new_bold.ttf
```

```bash
pyftsubset DelaGothicOne-Regular.ttf --unicodes=U+0020-024F,U+1E00-1EFF,U+2010-2030,U+20AC --output-file=dela_gothic_one.ttf
```

## Estante

El diseño está en [Diseño del estante](../../docs/superpowers/specs/2026-12-24-estante-design.md).

- Las cuatro vistas son filas de una sola lista (`LazyColumn`), la de la pantalla principal: así todo se desplaza junto. Están en `shelf/`; `ShelfRowLayout` decide cuántos lomos y portadas caben.
- El color de cada lomo lo calcula `SpineColorRepository`, del módulo `data`, en segundo plano, y se guarda con el tomo.
- Los estados cambian en `ReadingStatusRepository`. `ActiveReadingTimer` cuenta los 2 minutos de lectura activa; la voz suma los suyos.
- El menú de un tomo y sus diálogos son uno para toda la app: están en `volume/`.
- El mini reproductor (`player/`) maneja la voz con el mismo `VoiceControl` que el lector. Va en `RaccoonTailApp`, debajo de todas las pantallas menos el lector.

## Búsqueda y portadas

El diseño está en [Diseño de la búsqueda y las portadas](../../docs/superpowers/specs/2026-12-24-busqueda-y-portadas-design.md).

- `LibrarySearch`, del módulo `core-domain`, decide qué coincide. Busca sobre el estante ya cargado en memoria, sin consultas a la base de datos.
- `CoverRepository`, del módulo `data`, reúne las portadas posibles de un tomo, pone la elegida y la deshace. `CoverFiles` guarda las imágenes.
- **Al cambiar la portada de un tomo:** usar `SeriesDao.updateCover`, que también borra el color del lomo para que se calcule otra vez.
- El selector de fotos se registra en `VolumeDialogs`, para que la imagen llegue aunque Android cierre la app mientras se elige.

## Logo animado

`AnimatedLogo`, del módulo `design`, es el indicador para las esperas de pantalla completa. Lo usan la primera revisión de carpetas y los libros que tardan en abrirse, con los colores de la obra.

- Con "Quitar animaciones" activado en el celular muestra el logo quieto, y cambia al momento si se modifica con la app abierta.
- No espera por su cuenta: aparecer después de 1 segundo y quedarse al menos medio, como pide [Interfaz y navegación](../../docs/interfaz-y-navegacion.md#cargas-y-estados-vacíos), le toca a la pantalla que lo use. En la principal lo hace `withoutFlicker`, en `MainUiState.kt`; en las demás, `rememberLateWait`, del módulo `design`.
- Los trazados de `res/values/logo_paths.xml` los genera el script de la marca y no se editan a mano: ver [Brand](../../docs/brand/README.md#en-la-app-de-android).

## Lector

El módulo `reader` abre los EPUB con [Readium](https://github.com/readium/kotlin-toolkit) 3.4.0. El diseño está en [Diseño del lector EPUB mínimo](../../docs/superpowers/specs/2026-12-21-lector-epub-minimo-design.md) y en [Diseño del lector completo](../../docs/superpowers/specs/2026-12-27-lector-completo-design.md).

- `BookOpener` abre el archivo y calcula sus posiciones en segundo plano.
- `EpubPages` es el puente entre Compose y las páginas de Readium, que son un _fragment_ (una pieza de pantalla anterior a Compose). Por eso `MainActivity` es una `FragmentActivity`.
- `ReaderViewModel` guarda la posición en cada cambio de página, con el repositorio del módulo `data`.
- La apariencia se aplica con los ajustes propios de Readium. Al cambiarla, Readium solo conserva el porcentaje y la página se corre. Por eso, con la hoja abierta, un guion dentro de la página sujeta el párrafo que se leía (`PageHold.kt`) y mide lo que señalan las guías (`PageGuides.kt`). La foto que tapa la página mientras cambia está en `PageTransition.kt`.
- En cascada, Readium no pasa de una parte del libro a la siguiente al deslizar: lo hace `ScrollListener`, en `ScrollPages.kt`.
- Los controles toman los colores del tomo con `BookTheme`, del módulo `design`, que corrige los que no se leerían bien.
- El fin del tomo está en `app` (`ending/`), porque necesita la serie entera; el lector solo avisa de que se pasó de la última página.

## Carpetas

El módulo `folders` encuentra los EPUB de las carpetas elegidas. Solo lee: la app no pide permiso de escritura. El diseño está en [Diseño de las carpetas del usuario](../../docs/superpowers/specs/2026-12-22-carpetas-del-usuario-design.md) y el método de la huella, en [Arquitectura](../../docs/arquitectura.md#huella).

- `FolderChooser` agrega, quita y vuelve a elegir carpetas, y toma o suelta el permiso de cada una.
- `FolderScanner` hace la revisión: `FolderReader` lista los archivos y `FileFingerprinter`, del módulo `data`, calcula la huella de los nuevos.
- `FolderScans` decide cuándo se revisa. La revisión corre en `ScanWorker`, una tarea de WorkManager, para que siga aunque se cierre la app.
- Qué archivo es nuevo y cuál se mudó lo decide `FolderFilesRepository`, en el módulo `data`.
- Al abrir un libro, `BookFinder` (también en `data`) lo reconoce por su huella aunque llegue con otra dirección. El lector y la voz lo llaman antes de leer la posición guardada.
- WorkManager no arranca solo: lo configura `RaccoonTailApplication`, para que Hilt pueda crear sus tareas. Por eso el manifiesto quita su inicio automático.
- WorkManager agrega permisos normales a la app, que Android concede sin preguntar: saber si hay red, arrancar con el celular, mantenerlo despierto mientras trabaja y servicios en primer plano.

## Respaldo

El diseño está en [Diseño del respaldo y la recuperación](../../docs/superpowers/specs/2026-12-29-respaldo-y-recuperacion-design.md).

- El formato (`Backup`) y las reglas para sumar dos bibliotecas (`mergeLibraries`) están en `core-domain`, sin nada de Android.
- En el módulo `data`, `BackupArchive` escribe y lee el zip, `LibraryStore` lleva la colección a la base de datos y la trae, y `BackupRepository` reúne todo.
- `AutomaticBackups`, en `app`, deja el respaldo en la carpeta privada `auto-backup/` al salir de la app y una vez al día. Android copia solo esa carpeta: lo dice `res/xml/data_extraction_rules.xml`.
- `RelinkRepository` enlaza un tomo con el archivo que elige el usuario, y `FullCovers`, del módulo `importing`, cambia las miniaturas recuperadas por la portada completa. También pone la de los tomos cuya miniatura no cabía: tienen `cover_source` pero no `cover_path`.
- **Al agregar un dato que no se quiera perder:** sumarlo a `Library`, a `mergeLibraries` y a `LibraryStore`.

## Base de datos

La colección se guarda con Room en `collection.db`, dentro de la zona privada de la app. El diagrama está en [coleccion.dbml](../../docs/diagramas/base-de-datos/coleccion.dbml) y el diseño, en [Diseño del núcleo y la base de datos](../../docs/superpowers/specs/2026-12-22-nucleo-y-base-de-datos-design.md).

- Las tablas y consultas están en el paquete `database` del módulo `data`. Las demás partes no las usan directamente: pasan por un repositorio, como `SeriesRepository` o `ReadingPositionRepository`.
- `data/schemas/` guarda cómo son las tablas en cada versión. Lo genera Room al compilar y se sube a git.
- **Al cambiar una tabla:** subir `version` en `RaccoonTailDatabase`, escribir la migración (Room genera sola las sencillas, como añadir una columna o una tabla) y probar en `MigrationTest` que conserva los datos. Sin migración, la app falla al abrir la base de datos.
- `LegacyPositions` pasa a la base de datos las posiciones que guardaba la versión 0.1.0, una sola vez.

## Pruebas

`./gradlew test` las corre en la PC, sin celular. Las que necesitan algo de Android usan Robolectric, que lo imita; está fijado en Android 14 porque las versiones más nuevas piden Java 21.

## Pendientes

- `applicationId` es `app.raccoontail`. Cambiarlo más adelante obliga a reinstalar la app y se pierden sus datos, así que conviene confirmarlo antes de guardar datos reales.
- La versión de producción se compila sin R8, que quita el código sin usar y lo optimiza. Hay que decidirlo antes de publicar.
