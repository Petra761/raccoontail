# Arquitectura

Fecha de redacción: 20-12-2026

Documento de decisiones sobre cómo se organiza por dentro la app de Android de RaccoonTail: en qué partes se divide, cómo se comunican, dónde se guardan los datos, cómo se vigilan las carpetas, dónde vive la voz, cómo funciona sin internet, qué queda listo para compartir con otras plataformas y cómo se prueba. Estado: aprobado por el usuario el 20-12-2026.

## Índice

- [Contexto](#contexto)
- [Decisiones](#decisiones)
- [Conceptos en lenguaje llano](#conceptos-en-lenguaje-llano)
- [Estructura del repositorio](#estructura-del-repositorio)
- [Partes de la app y cómo se comunican](#partes-de-la-app-y-cómo-se-comunican)
- [Datos de la colección](#datos-de-la-colección)
- [Carpetas y archivos](#carpetas-y-archivos)
- [Lectura en voz alta en segundo plano](#lectura-en-voz-alta-en-segundo-plano)
- [Sin internet y consultas a catálogos](#sin-internet-y-consultas-a-catálogos)
- [Preparado para compartir con otras plataformas](#preparado-para-compartir-con-otras-plataformas)
- [Pruebas](#pruebas)
- [Enfoques considerados](#enfoques-considerados)
- [Alcance del MVP](#alcance-del-mvp)
- [Temas que quedan fuera de este documento](#temas-que-quedan-fuera-de-este-documento)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

## Contexto

Este documento parte de las decisiones aprobadas en [Formatos de archivo](./formatos-de-archivo.md), [Biblioteca y estantes](./biblioteca-y-estantes.md) y [Plataforma](./plataforma.md): una app nativa de Android en Kotlin, que lee EPUB con voz básica, sin internet, desde las carpetas del usuario y sin tocar sus archivos, y que consulta AniList, MangaUpdates y Open Library para proponer títulos.

Datos aportados por el usuario:

- Quiere aprender desarrollo nativo de Android. Su papel en el código será **revisar lo que escriba Claude**, por lo que el código debe poder leerse sin ayuda.
- Tiene experiencia en .NET y preguntó si la lógica podía hacerse con esa tecnología (ver decisión 2).
- Prefiere un repositorio organizado por tipo de entregable, con cada app en su carpeta y la documentación aparte del código.
- El kit de marca se guarda dentro de la documentación, en `docs/brand/` (cambio pedido por el usuario el 20-12-2026; antes quedaba fuera del repositorio).
- Su celular tiene Android 14.

## Decisiones

1. Todo el MVP se escribe en **Kotlin** y corre **dentro del celular, sin servidor propio**. Las consultas a catálogos van directamente del celular a cada servicio.
2. **.NET no se usa en el celular**: Readium no existe para .NET y choca con la decisión aprobada de hacer una app nativa en Kotlin. Una futura API en .NET, si la sincronización o la web la necesitan, queda abierta para esa sesión.
3. El repositorio se organiza **por tipo de entregable**: `apps/` con cada app (Android, web, landing, API) y la documentación aparte. El kit de marca vive en `docs/brand/`. Otras carpetas en la raíz se deciden cuando hagan falta.
4. La app de Android se divide en **pocos módulos** (opción B), con un **núcleo en Kotlin puro**, sin nada de Android.
5. La estructura sigue la **guía oficial de arquitectura de Google**, para que lo que el usuario lea en documentación y tutoriales coincida con el proyecto.
6. Las partes no se hablan directamente: la **colección guardada es la única fuente de verdad** y las pantallas la observan. La única excepción es el control de la voz desde el lector y el mini reproductor (ver [Lectura en voz alta en segundo plano](#lectura-en-voz-alta-en-segundo-plano)).
7. La colección se guarda en una base de datos **Room**, en la zona privada de la app. Los ajustes van en **DataStore** y las portadas como imágenes en la carpeta privada de la app.
8. La base de datos se documenta con un **diagrama DBML** en [coleccion.dbml](./diagramas/base-de-datos/coleccion.dbml), con el tipo de SQLite de cada columna y su tipo de Kotlin en una nota.
9. Las carpetas se leen con el **selector de carpetas de Android** (permiso duradero solo sobre las carpetas elegidas) y se revisan al abrir la app, al tocar "buscar ahora" y una vez al día mientras el celular carga (opción A).
10. Cada archivo guarda una **huella** que permite reconocerlo aunque se mueva o se renombre.
11. La lectura en voz alta es un **servicio propio dentro del módulo Voz**, que sigue con la pantalla apagada y tiene controles en la notificación (opción A). El módulo no fija motor ni voces.
12. Las consultas al catálogo que no se pudieron hacer quedan en una **cola automática** que se ejecuta sola al volver la conexión (opción A). Las respuestas y portadas se guardan, y cada catálogo es una pieza intercambiable.
13. Las pruebas siguen el modelo de **muchas pruebas rápidas abajo y pocas arriba**, más una lista corta de pruebas a mano en el celular (opción A).
14. Las pantallas se hacen con **Jetpack Compose** y el lector se apoya en **Readium** (confirmadas las dos propuestas de [Plataforma](./plataforma.md)).
15. Si la voz suena y el usuario pasa páginas, **la voz no se mueve** y aparece un botón "leer desde aquí". Si se abre otro libro, la voz sigue con el suyo hasta que el usuario la detenga.
16. **El selector de archivo de un tomo entra en el MVP**: un tomo en español y en inglés es un solo tomo, y al abrirlo se elige cuál leer, con el español por defecto. Adelanta lo que [Biblioteca y estantes](./biblioteca-y-estantes.md) dejaba para después del MVP. Precisado el 21-12-2026 en [Interfaz y navegación](./interfaz-y-navegacion.md): se pregunta solo la primera vez; después se abre el último archivo leído.
17. Un libro aprobado sin conexión se consulta igual cuando vuelve internet, y el resultado llega como **sugerencia** que el usuario acepta o descarta. Nada aprobado cambia sin su permiso.
18. En "Continúa leyendo", al terminar un tomo **la tarjeta avanza al siguiente** si el usuario lo tiene. Si no lo tiene, la serie sale y vuelve sola cuando se importe.
19. Nada de lo propuesto se descarta: el MVP solo define qué llega primero.
20. **Versión mínima: Android 14** (nivel 34), la del celular del usuario. Se puede bajar si algún día se publica en Google Play (confirmado por el usuario el 20-12-2026, en la sesión del esqueleto).
21. El código Kotlin se formatea y revisa con **ktlint**, a través de Spotless, con el estilo de Android Studio. Además corre Android Lint (decidido por el usuario el 20-12-2026).

Decisiones de construcción tomadas por Claude, sin objeción del usuario (otras más pequeñas están marcadas como "decisión de Claude" en su sección):

- Los nombres dentro del código van en **inglés**; la documentación sigue en español.
- Las consultas por internet se hacen con **Ktor**, que también sirve en Kotlin Multiplatform.
- Las piezas se conectan con **Hilt**, solo en los módulos de Android. El núcleo recibe sus piezas de forma simple, sin Hilt.

## Conceptos en lenguaje llano

| Concepto                   | Qué es                                                                                                    | Por qué importa aquí                                                             |
| -------------------------- | --------------------------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------- |
| Módulo                     | Carpeta del proyecto que se compila por separado y solo usa lo que otro módulo le deja ver                | Impide que las partes se mezclen por accidente y permite revisar por partes      |
| Kotlin puro                | Código sin nada propio de Android                                                                         | Es lo que podría compartirse algún día con una web o con iOS                     |
| Única fuente de verdad     | Un solo lugar donde vive cada dato; los demás lo leen de ahí                                              | Evita dos copias del progreso que se contradigan                                 |
| Base de datos              | Archivo ordenado en tablas que permite buscar rápido                                                      | Guarda la colección fuera de los archivos del usuario                            |
| Room                       | Herramienta oficial de Google para usar SQLite, la base de datos que trae Android                         | Es la más documentada y también sirve en Kotlin Multiplatform                    |
| Migración                  | Paso que adapta los datos guardados cuando cambian las tablas en una versión nueva                        | Si falla, se pierden datos; por eso se prueba                                    |
| DataStore                  | Sistema de Google para guardar preferencias pequeñas                                                      | Ajustes como el tema o mostrar el título en español                              |
| ViewModel                  | Pieza que prepara los datos de una pantalla y sobrevive a giros del celular                               | Separa lo que se muestra de cómo se obtiene                                      |
| Jetpack Compose            | Forma actual de hacer pantallas: se describen en Kotlin y se redibujan solas cuando cambian los datos     | Encaja con observar la colección guardada                                        |
| Servicio en primer plano   | Forma de Android de dejar que una app trabaje con la pantalla apagada, mostrando siempre una notificación | Es lo que permite escuchar el libro con el celular bloqueado                     |
| Media3                     | Herramienta de Google para reproducir audio, con controles en la notificación y la pantalla de bloqueo    | Readium la usa para la voz en segundo plano                                      |
| WorkManager                | Herramienta de Google para tareas que deben cumplirse aunque se cierre la app                             | Revisión diaria de carpetas, cola de consultas al catálogo y respaldo automático |
| Inyección de dependencias  | Cada pieza recibe lo que necesita en vez de crearlo ella misma                                            | Permite probar cada pieza con piezas falsas                                      |
| Hilt                       | Herramienta oficial de Google para la inyección de dependencias                                           | Conecta los módulos de Android                                                   |
| Ktor                       | Herramienta de Kotlin para hacer consultas por internet                                                   | Sirve en el núcleo de Kotlin puro y en Kotlin Multiplatform                      |
| Kotlin Multiplatform (KMP) | Forma de compartir código Kotlin entre Android, iOS y web                                                 | El núcleo queda listo para ello, sin construirlo todavía                         |
| Huella                     | Tamaño del archivo más un resumen de su contenido, como una firma                                         | Reconoce un archivo movido o renombrado                                          |
| Prueba automática          | Pequeño programa que usa una parte de la app y comprueba el resultado                                     | Avisa si un cambio rompe otra cosa y describe qué se espera de cada parte        |

## Estructura del repositorio

```text
raccoontail/
├── apps/
│   ├── android/     proyecto Kotlin con sus módulos (MVP)
│   ├── web/         futuro
│   ├── landing/     pendiente
│   └── api/         solo si la sincronización o la web lo necesitan
└── docs/            documentación, diagramas y kit de marca (brand/)
```

- El kit de marca está en `docs/brand/`, como parte de la documentación.
- Si algún día el núcleo se comparte con Kotlin Multiplatform, saldría de `apps/android/` a una carpeta común, por ejemplo `shared/`. Esa carpeta no se crea ahora.

## Partes de la app y cómo se comunican

### Módulos

| Módulo en el código | Parte       | Qué hace                                                                                                                | Tipo        |
| ------------------- | ----------- | ----------------------------------------------------------------------------------------------------------------------- | ----------- |
| `core-domain`       | Núcleo      | Modelos de la colección (serie, tomo, archivo, estado), sus reglas y la deducción de obra y tomo a partir de las pistas | Kotlin puro |
| `core-catalog`      | Catálogos   | Consultas a AniList, MangaUpdates y Open Library, cada una como pieza intercambiable                                    | Kotlin puro |
| `data`              | Datos       | Base de datos Room, ajustes en DataStore, portadas guardadas y apertura de los EPUB                                     | Android     |
| `folders`           | Carpetas    | Acceso a las carpetas elegidas, revisión, huella y detección de archivos movidos o borrados                             | Android     |
| `importing`         | Importación | Convierte archivos nuevos en propuestas para la lista de revisión y ejecuta la cola de consultas                        | Android     |
| `reader`            | Lector      | Muestra el libro con Readium, guarda posición y marcadores                                                              | Android     |
| `voice`             | Voz         | Servicio de lectura en voz alta en segundo plano                                                                        | Android     |
| `design`            | Diseño      | Tema, letras, colores de cada obra y piezas de libro (faja, cinta, solapas, repisa) que comparten las pantallas         | Android     |
| `app`               | Pantallas   | Pantalla principal, ficha de serie, revisión, búsqueda y ajustes; navegación y unión de todas las piezas                | Android     |

Las pantallas de biblioteca, revisión y ajustes viven dentro de `app`, cada una en su propio paquete. Si alguna crece mucho, puede pasar a su propio módulo más adelante.

### Quién usa a quién

```mermaid
flowchart TD
    app[app: pantallas]
    reader[reader: lector]
    voice[voice: voz]
    importing[importing: importación]
    folders[folders: carpetas]
    data[data: datos]
    design[design: piezas y colores]
    catalog[core-catalog: catálogos]
    domain[core-domain: núcleo]

    app --> reader
    app --> voice
    app --> importing
    app --> folders
    app --> data
    app --> design
    reader --> data
    reader --> design
    voice --> data
    importing --> folders
    importing --> catalog
    importing --> data
    folders --> data
    data --> domain
    design --> domain
    catalog --> domain
```

Reglas:

- Las flechas van en un solo sentido. Ningún módulo usa a `app`, y el núcleo no usa a nadie.
- Los módulos de Kotlin puro (`core-domain`, `core-catalog`) no pueden depender de módulos de Android.
- Dentro de cada módulo de Android se sigue la guía de Google: la pantalla (Compose) muestra, el ViewModel prepara los datos y los repositorios los leen y escriben.
- El libro que vuela entre una portada y el lector lo dibuja `app` en una capa encima de todas las pantallas. El lector solo avisa de que su primera página ya se ve, y no sabe que esa capa existe.

### La colección como única fuente de verdad

Las partes no se llaman entre sí para avisarse de cambios. Cada una escribe en la colección guardada y las demás observan lo que les interesa. Ejemplos:

- La voz guarda su posición en `reading_progress` y, al abrir el libro más tarde, el lector continúa donde se quedó la voz.
- La cola de consultas recibe la respuesta del catálogo, actualiza la fila en `review_item` y la lista de revisión muestra la propuesta nueva.
- La revisión de carpetas marca un archivo como no encontrado y el estante muestra el aviso.

## Datos de la colección

El diagrama completo, con todas las columnas, está en [coleccion.dbml](./diagramas/base-de-datos/coleccion.dbml). Se puede ver de forma visual pegándolo en un visor de DBML, como dbdiagram.io.

### Dónde se guarda cada cosa

| Qué                                                      | Dónde                                       |
| -------------------------------------------------------- | ------------------------------------------- |
| Títulos, series, tomos, estados, progreso, marcadores    | Base de datos Room                          |
| Respuestas del catálogo                                  | Base de datos Room                          |
| Ajustes (tema, título en español, apariencia del lector) | DataStore                                   |
| Portadas elegidas y descargadas                          | Imágenes en la carpeta privada de la app    |
| Libros del usuario                                       | Sus carpetas; la app nunca escribe en ellas |

Al desinstalar la app, su zona privada se borra con todo lo anterior. La protegen el archivo de respaldo y la copia automática de Android: ver [Sincronización y respaldo](./sincronizacion-y-respaldo.md).

### Convenciones del diagrama

- El tipo de cada columna es el que guarda SQLite: `integer`, `text` o `real`. La nota da el tipo de Kotlin.
- Las fechas son `integer` con milisegundos desde 1970 (`Instant` en Kotlin).
- Los sí o no son `integer` 0 o 1 (`Boolean`).
- Los valores fijos, como estados o tipos, son `text` con el nombre del valor (`enum class` en Kotlin).
- Las tablas marcadas "Después del MVP" ya están decididas, pero no se crean en el MVP.

### Tablas

```mermaid
erDiagram
    watched_folder ||--o{ book_file : contiene
    book_file ||--o| review_item : "se revisa en"
    review_item ||--o{ review_match : "tiene coincidencias"
    catalog_entry ||--o{ review_match : aparece
    series ||--o{ volume : agrupa
    series ||--o{ series_title : "se llama"
    series }o--o{ author : "escrita por"
    volume ||--o{ book_file : "tiene archivos"
    book_file ||--o| reading_progress : avanza
    book_file ||--o{ bookmark : marca
    book_file ||--o{ previous_address : "estuvo en"
```

| Tabla                           | Qué guarda                                                                                                     | MVP     |
| ------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------- |
| `watched_folder`                | Carpetas elegidas, con su permiso y la fecha de la última revisión                                             | Sí      |
| `book_file`                     | Cada archivo encontrado: dirección, nombre real, formato, huella, si está presente y los datos que trae dentro | Sí      |
| `previous_address`              | Direcciones que tuvo cada archivo antes de moverse, para seguir reconociéndolo                                 | Sí      |
| `review_item`                   | Lista de revisión: estado, propuesta e intentos de consulta. Las filas que esperan conexión forman la cola     | Sí      |
| `review_match`                  | Coincidencias cuando hay varias, para que el usuario elija                                                     | Sí      |
| `catalog_entry`                 | Respuestas guardadas de AniList, MangaUpdates y Open Library, y su portada descargada                          | Sí      |
| `series`                        | Una obra en un formato; la light novel y el manga son dos series                                               | Sí      |
| `series_title`                  | Todos los títulos conocidos de una serie, para buscar por cualquiera                                           | Sí      |
| `author`, `series_author`       | Autores de cada serie; se guardan desde el MVP aunque el filtro llegue después                                 | Sí      |
| `volume`                        | Un tomo tal como se ve en el estante: número, portada, estado de lectura                                       | Sí      |
| `reading_progress`              | Posición actual en cada archivo, en el formato de Readium                                                      | Sí      |
| `bookmark`                      | Marcadores                                                                                                     | Sí      |
| `collection`, `collection_item` | Colecciones propias                                                                                            | Después |
| `series_link`                   | Enlace "también en manga" o "también en novela"                                                                | Después |

Reglas que el modelo refleja de documentos aprobados:

- Un archivo no pertenece a ningún tomo hasta que el usuario lo aprueba en la revisión.
- Un libro que no pertenece a una serie es una serie de un solo tomo **sin número**. Con número sería una serie de la que solo se tiene ese tomo.
- Un archivo puede no tener carpeta ni huella (decidido por el usuario el 22-12-2026): son los que se abren sueltos con "Abrir EPUB". La revisión de carpetas calcula la huella que falta y une el archivo suelto con el de la carpeta, sin perder el progreso.
- Quitar una serie borra sus tomos, su progreso y sus marcadores, todo o nada. Sus archivos quedan registrados como ignorados, con el motivo `REMOVED_FROM_LIBRARY`; lo hace `RemoveSeriesRepository`. Quitar una carpeta no borra archivos ni progreso.
- El progreso se guarda **por archivo**, y el tomo muestra el del último archivo leído.
- Un tomo puede tener varios archivos, por ejemplo el mismo tomo en español y en inglés. **El selector de archivo entra en el MVP** (decidido por el usuario, adelanta lo que [Biblioteca y estantes](./biblioteca-y-estantes.md) dejaba para después). Al aprobar un archivo de un tomo que ya está en el estante, se une a ese tomo. Al abrir por primera vez un tomo con varios archivos, el usuario elige cuál leer, con el español marcado por defecto; después se abre el último leído. Los archivos ignorados y "Quitar de la biblioteca" se describen en [Interfaz y navegación](./interfaz-y-navegacion.md).
- Un archivo no encontrado conserva su tomo, su progreso y sus marcadores.
- Un archivo recuperado de un respaldo todavía no tiene dirección en el celular: se guarda como no encontrado, con una provisional (`backup:` y su huella), hasta que se enlaza.
- `status_changed_at` (desde la versión 7 de la base) guarda cuándo cambió el estado de un tomo. Al sumar un respaldo gana el cambio más reciente.
- El color del lomo (`spine_color`) sale de la portada con la biblioteca Palette de Google. Se calcula una vez, en segundo plano, y se guarda: hacerlo al dibujar obligaría a leer todas las portadas al deslizar. Junto a él se guarda un segundo color (`accent_color`, desde la versión 6 de la base) para los filetes de los controles del lector.
- El estado de lectura cambia solo y se puede cambiar a mano. El cambio automático solo avanza, nunca retrocede (decisión 23 de [Interfaz y navegación](./interfaz-y-navegacion.md)). Lo cambian el lector y la voz al contar 2 minutos de lectura o al llegar al final, a través de `ReadingStatusRepository`; `status_set_manually` anota si el estado actual lo eligió el usuario.

Qué series aparecen en "Continúa leyendo" (decidido por el usuario). No se guarda un estado por serie: se calcula a partir de sus tomos.

- Una serie aparece si tiene un tomo en "leyendo", o si su último tomo terminado tiene un tomo siguiente en el estante.
- Al terminar un tomo, la tarjeta avanza al siguiente: "Sigue: tomo N".
- Si no hay tomo siguiente en el estante, la serie sale de "Continúa leyendo". Si más adelante se importa, vuelve sola.

## Carpetas y archivos

### Acceso

- El usuario elige cada carpeta con el selector de Android. Android le da a la app permiso de lectura duradero solo sobre esas carpetas.
- La app nunca pide permiso de escritura ni "acceso a todos los archivos".
- Si Android retira el permiso, la carpeta queda marcada sin acceso y la app pide volver a elegirla. Los datos no se pierden.
- Android no deja elegir la carpeta "Descargas" entera ni la raíz del almacenamiento; una subcarpeta sí.
- Ninguna carpeta vigilada está dentro de otra: si se elige una subcarpeta de una ya vigilada, no se agrega; si se elige la que la contiene, reemplaza a la pequeña. Así ningún archivo aparece dos veces.

### Cuándo se revisan

| Momento                                      | Cómo                                                               |
| -------------------------------------------- | ------------------------------------------------------------------ |
| Al abrir la app                              | Revisión de todas las carpetas                                     |
| Con "Buscar libros nuevos ahora", en Ajustes | Revisión de todas las carpetas                                     |
| Una vez al día                               | Trabajo programado con WorkManager, solo mientras el celular carga |

La detección no es instantánea: un archivo copiado con la app cerrada aparece la próxima vez que se abra o en la revisión diaria. Cubre el uso real del usuario, que copia el libro y luego abre la app para leerlo.

### Qué pasa en cada revisión

```mermaid
flowchart TD
    A[Revisar todas las carpetas vigiladas] --> B[Listar archivos y comparar con lo guardado]
    B --> I[Paso 1: archivos guardados que ya no aparecen]
    I --> J[Marcarlos como archivo no encontrado]
    J --> C{Paso 2: para cada archivo listado, es conocido y sin cambios}
    C -->|Sí| D[Nada que hacer]
    C -->|Misma dirección, contenido cambiado| K[Mismo archivo: nueva huella, conserva progreso y marcadores]
    C -->|Desconocido| E[Calcular huella]
    E --> F{La huella coincide con un archivo no encontrado}
    F -->|Sí, o con uno suelto| G[Volver a enlazarlo: conserva tomo, progreso y marcadores]
    F -->|No| H[Archivo nuevo: pasa a importación y a la lista de revisión]
```

El orden importa: primero se marcan los que faltan y después se buscan coincidencias. Así, un archivo renombrado se reconoce como el mismo y no como un duplicado.

- **Movido a otra carpeta vigilada o renombrado:** la huella lo reconoce y se vuelve a enlazar solo.
- **Borrado o movido fuera de las carpetas vigiladas:** queda como "archivo no encontrado", como ya está decidido, y se puede enlazar a mano.
- **Archivo suelto o no encontrado con un gemelo presente en una carpeta** (misma huella): se unen. Queda el progreso más reciente y se juntan los marcadores; si el otro progreso iba más adelante, el lector ofrece volver a esa página. Cubre abrir con "Abrir EPUB" un libro que ya está en la carpeta, y copiar un archivo y borrar el original más tarde. Si los dos tienen tomos distintos, no se unen.
- **Al abrir un libro** también se mira su huella, antes de leer la posición guardada. Un mismo libro puede llegar con varias direcciones (la de "Abrir EPUB", la de su carpeta o la que tenía antes de moverse) y así se abre siempre en su página.
- **Libro abierto mientras se mueve:** el lector y la voz lo identifican por su dirección, así que el archivo recuerda todas las que tuvo (`previous_address`) y el progreso sigue en el mismo registro.
- **Archivo que no se puede leer** (por ejemplo, a medio copiar): se salta y se intenta en la siguiente revisión, sin detener las demás.
- **Copia de un archivo que sigue presente** (misma huella): entra a la lista de revisión como copia exacta (`duplicate_of_file_id`), con "Ignorar copia". Si después se borra el original, su tomo pasa a la copia y deja de estar ignorada.
- **Archivo sin aprobar o ignorado que cambia de contenido:** se importa otra vez. Cubre un libro que se revisó a medio copiar.
- **Archivo cambiado en el mismo lugar** (mismo nombre, contenido nuevo): decisión de Claude, se trata como el mismo archivo y conserva progreso y marcadores. Si la posición exacta ya no sirve en la versión nueva, el lector abre en el mismo porcentaje de avance.
- **Carpeta quitada por el usuario o sin permiso:** decisión de Claude, sus archivos quedan como "archivo no encontrado". No se borra ningún tomo, progreso ni marcador. Borrar datos de la colección será siempre una acción explícita del usuario.
- **Archivos sueltos fuera de las carpetas vigiladas:** a la biblioteca los libros solo entran desde carpetas vigiladas, como dice la decisión 11 de [Biblioteca y estantes](./biblioteca-y-estantes.md). "Abrir EPUB" abre un archivo suelto y guarda su progreso, pero no lo agrega. Lo mismo hace "Abrir con" desde otra app (pedido por el usuario el 22-12-2026). Desde el 24-12-2026 solo queda "Abrir con": el botón "Abrir EPUB" era provisional.
- **"Abrir con":** RaccoonTail aparece entre las opciones de Android para un `.epub`. Solo acepta archivos que comparte otra app (`content://`), porque cualquiera puede enviar la petición. El libro se abre en la ventana que ya existe y ocupa el lugar del que se leía: así nunca hay dos lectores guardando a la vez.

### Importación

Al terminar cada búsqueda, en la misma tarea en segundo plano, `importing` abre cada libro nuevo, lee sus datos y deja una propuesta en `review_item`. Cada libro se guarda por separado: si Android interrumpe la tarea, la siguiente búsqueda sigue con el resto. `folders` no conoce a `importing`: solo avisa a través de la interfaz `AfterScan`.

La agrupación por serie no se guarda. `core-domain` la calcula al mostrar la lista, así que aprobar o corregir un libro reordena los demás.

### Huella

Es la firma que reconoce un archivo aunque se mueva o se renombre. El método es fijo: la web debe dar **exactamente el mismo texto**, y cambiarlo obligaría a recalcular todas las guardadas.

1. **Inicio:** los primeros 65 536 bytes, o el archivo entero si es más corto.
2. **Final:** los últimos 65 536 bytes de lo que quede después del inicio, o todo ese resto si es más corto. Puede estar vacío.
3. SHA-256 de inicio y final, uno detrás de otro.
4. La huella es el texto `1-<tamaño en bytes>-<SHA-256 en hexadecimal, en minúsculas>`. El `1` es la versión del método.

Valores para comprobar otra implementación:

| Contenido del archivo | Huella                                                                 |
| --------------------- | ---------------------------------------------------------------------- |
| Vacío                 | `1-0-e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855` |
| `hola`                | `1-4-b221d9dbb083a7f33428d7c2a3c3198ae925614d70210e28716ccaa7cd4ddb79` |

- **Por qué no el archivo entero:** leer 128 KB tarda lo mismo con un libro de 1 MB que con uno de 100.
- **Por qué basta:** EPUB y CBZ son ZIP, y al final de un ZIP hay un índice con una suma de control de cada archivo interno. Cambiar un capítulo cambia la huella. En un formato que no sea ZIP, como PDF, no se vería un cambio en el centro que conserve el tamaño.
- **Cuándo se calcula:** al abrir un libro y, en la revisión de carpetas, solo para los archivos nuevos o cambiados, es decir, cuando varía el tamaño o la fecha.

## Lectura en voz alta en segundo plano

```mermaid
flowchart LR
    S[Servicio de voz en el módulo voice] -->|lee con| R[Navegador de voz de Readium]
    R -->|motor enchufable| M[Motor de voz: se decide en la sesión de voces]
    S -->|sesión de Media3| N[Notificación y pantalla de bloqueo]
    S -->|guarda posición cada pocos segundos y al pausar| P[(reading_progress)]
    L[Pantalla del lector] <-->|control de Media3: botones y frase actual| S
```

Cómo se hablan la voz y el lector:

- **Órdenes y frase actual:** la pantalla del lector se conecta al servicio con el control estándar de Media3, el mismo que usa la notificación. Por ahí van pausa, velocidad y saltos, y llega al momento la frase que se está leyendo para resaltarla. Es una excepción acotada a la regla de la decisión 6: las órdenes no pueden pasar por la base de datos y el resaltado necesita ser inmediato.
- **Posición guardada:** el servicio la escribe en `reading_progress` cada pocos segundos y al pausar, no en cada frase.
- El lector no depende del módulo `voice` al compilar. Solo conoce el control de Media3, así que se pueden revisar por separado.
- El **mini reproductor** de `app` usa el mismo control (`VoiceControl`, en `reader`) para pausar y detener la voz fuera del lector.

Si el usuario pasa páginas mientras la voz suena (decidido por el usuario):

- Hojear no mueve la voz. El audio sigue donde iba.
- Aparece un botón **"leer desde aquí"** que lleva la voz a la página que se está viendo.
- Al volver a la frase que se lee, la pantalla la sigue de nuevo.
- La posición guardada en `reading_progress` es la de la voz mientras suena. Al detenerla, vuelve a ser la de la lectura en pantalla.
- Si la voz lee un libro y se abre otro en el lector, la voz sigue con el suyo hasta que el usuario la detenga.

- La voz vive en un **servicio en primer plano** del módulo `voice`, no en la pantalla del lector. Sigue leyendo con la pantalla apagada o con otra app abierta.
- El servicio usa el **navegador de voz de Readium** (versión 3 o posterior), que lee la publicación sin necesidad de tener el lector abierto y se conecta con **Media3** para los controles de la notificación.
- La pantalla del lector es un cliente del servicio: muestra pausa, velocidad y saltos, y resalta la frase que se está leyendo.
- La posición se guarda en `reading_progress`, así que al abrir el libro después de escuchar se continúa donde se quedó la voz.
- El módulo no sabe qué motor ni qué voces se usan. Readium permite enchufar el motor por separado; esa elección es de la sesión de voces.
- El temporizador para dormir, cuando llegue, irá en este mismo servicio.

## Sin internet y consultas a catálogos

| Parte                                | Sin internet                                                          |
| ------------------------------------ | --------------------------------------------------------------------- |
| Leer, escuchar, marcadores, progreso | Funciona igual                                                        |
| Estante, búsqueda, filtros           | Funciona igual                                                        |
| Detectar archivos nuevos             | Funciona igual                                                        |
| Propuesta de obra y tomo             | Se arma solo con los datos del archivo                                |
| Identificar libro                    | Muestra lo ya consultado antes; las búsquedas nuevas esperan conexión |
| Portadas del catálogo ya descargadas | Se ven igual                                                          |

### Cola automática de consultas

1. Un archivo nuevo sin conexión entra a la revisión con estado "espera conexión" (`PENDING_LOOKUP`) y una propuesta hecha con los datos del archivo.
2. El usuario puede aprobarla así o esperar.
3. WorkManager ejecuta la consulta cuando vuelve la conexión, aunque la app esté cerrada.
4. La respuesta se guarda en `catalog_entry` y la propuesta se actualiza en la lista de revisión.
5. Si la consulta falla, se reintenta más tarde con esperas crecientes. Los intentos quedan anotados en `review_item`. Tras varios intentos fallidos queda como `LOOKUP_FAILED`, y si el catálogo no encuentra nada, como `NO_MATCH`. En los dos casos el usuario puede usar "Identificar libro".

Si el usuario aprobó el libro sin conexión (decidido por el usuario):

- La consulta se hace igual cuando vuelve la conexión.
- Si el catálogo encuentra algo, aparece como **sugerencia** en la lista de revisión: "¿Es _Make Heroine ga Oosugiru!_?". El usuario acepta o descarta.
- Nada de lo aprobado cambia sin que el usuario acepte. Si descarta, no se vuelve a sugerir para ese libro.

### Catálogos como piezas intercambiables

- Cada catálogo es una pieza dentro de `core-catalog` que responde igual hacia el resto de la app: busca por texto y devuelve obras con sus títulos, tipo, año y portada.
- Agregar o quitar un catálogo no toca las demás partes.
- Las respuestas guardadas evitan repetir consultas y ayudan a respetar los límites de uso gratuito, verificados el 22-12-2026: AniList admite 30 consultas por minuto; MangaUpdates, unas 2 búsquedas por segundo, y Open Library, 1 por segundo. La app espera entre consultas para no pasarlos.
- La app se identifica ante ellos con su nombre, su versión y la dirección del repositorio público. Solo viaja el título que se busca.
- Las condiciones completas y el reparto de cada paso están en el [Diseño de los catálogos en línea](./superpowers/specs/2026-12-22-catalogos-en-linea-design.md).

### Los libros no salen a internet

Un EPUB puede traer código. Mientras la app no tuvo permiso de internet, ese código no podía conectarse a nada; con los catálogos lo tiene. Por eso el lector manda todas las conexiones de sus páginas a una dirección del propio celular donde no escucha nadie. Las páginas del libro no lo notan, porque Readium las entrega sin usar la red.

Comprobado el 22-12-2026 en el emulador con un EPUB de prueba: sin esta medida su código abría una conexión, y con ella falla. La opción `blockNetworkLoads` de Android no lo impedía.

## Preparado para compartir con otras plataformas

Nada de esto se construye ahora. Son reglas para no cerrarse puertas.

| Parte                  | Se podría compartir con | Qué se hace desde ya                                                          |
| ---------------------- | ----------------------- | ----------------------------------------------------------------------------- |
| `core-domain`          | Web e iOS, con KMP      | Kotlin puro, sin nada de Android ni de Java que tenga alternativa en Kotlin   |
| `core-catalog`         | Web e iOS, con KMP      | Ktor y herramientas de Kotlin que funcionan en varias plataformas             |
| Base de datos (`data`) | Quizá, con Room         | Room ya sirve en KMP. Room 3.0 añade web, pero está en versión de prueba      |
| Lector y voz           | No                      | Readium tiene ediciones separadas para web e iOS; cada plataforma usa la suya |
| Pantallas              | No                      | Cada plataforma hace las suyas                                                |

Si la sincronización o la web terminan usando una API en .NET, esa API no puede reutilizar el núcleo en Kotlin. En ese caso, los datos que se intercambian se describen en un contrato común. Eso se decide en la sesión de sincronización.

## Pruebas

| Nivel                      | Qué se prueba                                                                                        | Dónde corre               |
| -------------------------- | ---------------------------------------------------------------------------------------------------- | ------------------------- |
| Núcleo                     | Deducción de obra y tomo (por ejemplo, `m4k3ine001` da "makeine", tomo 1), reglas de estados, huella | En la PC, sin celular; CI |
| Catálogos                  | Lectura de respuestas de cada catálogo, con respuestas simuladas, sin internet                       | En la PC; CI              |
| Base de datos              | Consultas principales y, sobre todo, que las migraciones conserven los datos                         | En la PC; CI              |
| Pantallas                  | Recorridos clave: importar y revisar, Continúa leyendo, abrir un libro                               | En la máquina del usuario |
| Lista manual en el celular | Ver abajo                                                                                            | En el celular del usuario |

Libros de prueba:

- EPUB propios o de dominio público, guardados en el repositorio.
- Los EPUB de fans del usuario se usan solo en su máquina, fuera del repositorio, porque no se pueden publicar.

Lista manual en el celular:

1. Voz durante 30 minutos con la pantalla apagada, con controles desde la notificación.
2. Mover un libro a otra carpeta vigilada y renombrarlo: debe conservar progreso y marcadores.
3. Borrar un libro: debe quedar como "archivo no encontrado".
4. Importar en modo avión y después recuperar la conexión: la propuesta debe llegar sola.
5. Activar "reducir movimiento": no debe haber animaciones.

CI, según las reglas del usuario para proyectos de una persona:

- Corre solo en el PR de `develop` a `master`, con las pruebas del núcleo, catálogos y base de datos, que no necesitan celular.
- Las pruebas de pantallas y la lista manual se hacen en la máquina y el celular del usuario.
- El rendimiento se mide en local, fuera del CI. El del estante, en el celular del usuario, con una biblioteca inventada de 60 series y la copia de prueba sin depuración.

Las herramientas concretas de prueba se eligen al planificar la construcción.

## Enfoques considerados

### Lenguaje de la lógica

| Enfoque                     | A cambio de                                                           | Resultado                                                                 |
| --------------------------- | --------------------------------------------------------------------- | ------------------------------------------------------------------------- |
| Kotlin en todo el celular   | Nada importante; es lo que el usuario quiere aprender                 | **Elegido**                                                               |
| .NET en el celular          | Sin Readium para .NET; contradice la app nativa en Kotlin ya aprobada | Descartado                                                                |
| Servidor .NET con la lógica | Sin internet no reconocería libros; costo de mantener un servidor     | Descartado para el MVP; una API .NET queda abierta para la sincronización |

### División en partes

| Enfoque                                    | A cambio de                                                      | Resultado                                      |
| ------------------------------------------ | ---------------------------------------------------------------- | ---------------------------------------------- |
| A. Un solo módulo                          | Fronteras solo por disciplina; desenredar para compartir después | Descartado                                     |
| B. Pocos módulos con núcleo en Kotlin puro | Algo más de configuración al crear piezas nuevas                 | **Elegido**: fácil de revisar y listo para KMP |
| C. Kotlin Multiplatform desde el inicio    | Complejidad mientras se aprende, para una web aún sin diseñar    | Descartado por ahora                           |

### Base de datos

| Enfoque          | A cambio de                                  | Resultado   |
| ---------------- | -------------------------------------------- | ----------- |
| A. Room          | Nada importante                              | **Elegido** |
| B. SQLDelight    | Menos material para aprender Android         | Descartado  |
| C. Archivos JSON | Búsquedas lentas y riesgo de daño al guardar | Descartado  |

### Acceso a carpetas

| Enfoque                            | A cambio de                                                               | Resultado   |
| ---------------------------------- | ------------------------------------------------------------------------- | ----------- |
| A. Selector de carpetas de Android | Detección no instantánea con la app cerrada                               | **Elegido** |
| B. Acceso a todos los archivos     | Permiso amplio restringido por Google Play; solo avisa con la app abierta | Descartado  |

### Lugar de la voz

| Enfoque                             | A cambio de                                                    | Resultado   |
| ----------------------------------- | -------------------------------------------------------------- | ----------- |
| A. Servicio propio en el módulo Voz | Coordinar servicio y pantalla a través de la posición guardada | **Elegido** |
| B. Dentro de la pantalla del lector | Se corta al bloquear el celular                                | Descartado  |
| C. Voz propia sin Readium           | Rehacer resaltado y saltos que Readium ya trae                 | Descartado  |

### Consultas sin conexión

| Enfoque             | A cambio de                          | Resultado   |
| ------------------- | ------------------------------------ | ----------- |
| A. Cola automática  | Una pieza más con WorkManager        | **Elegido** |
| B. Reintento manual | Depende de que el usuario se acuerde | Descartado  |

### Pruebas

| Enfoque                                       | A cambio de                                | Resultado   |
| --------------------------------------------- | ------------------------------------------ | ----------- |
| A. Muchas abajo, pocas arriba, lista manual   | Mantener la lista manual                   | **Elegido** |
| B. Casi todo a mano                           | Errores que vuelven sin que nadie lo note  | Descartado  |
| C. Todo automático con celular simulado en CI | Lento, gasta minutos de CI, fallos al azar | Descartado  |

### Pantallas y lector

| Enfoque                                     | A cambio de                                       | Resultado   |
| ------------------------------------------- | ------------------------------------------------- | ----------- |
| Jetpack Compose                             | Nada importante                                   | **Elegido** |
| Pantallas en XML                            | Forma antigua, ya no recomendada para apps nuevas | Descartado  |
| Readium                                     | Nada importante                                   | **Elegido** |
| Lector propio sobre un navegador incrustado | Meses de trabajo                                  | Descartado  |

## Alcance del MVP

| Área                     | Entra en el MVP                                                                                                                |
| ------------------------ | ------------------------------------------------------------------------------------------------------------------------------ |
| Repositorio              | `apps/android/` y `docs/`                                                                                                      |
| Módulos                  | `core-domain`, `core-catalog`, `data`, `folders`, `importing`, `reader`, `voice`, `design`, `app`                              |
| Base de datos            | Todas las tablas del diagrama salvo las marcadas "Después del MVP"                                                             |
| Carpetas                 | Selector de Android, revisión al abrir, "buscar ahora" y revisión diaria con el celular cargando, huella y reenlace automático |
| Voz                      | Servicio en primer plano con Readium y Media3, controles en la notificación, resaltado de la frase                             |
| Sin internet             | Todo salvo consultas nuevas; cola automática y respuestas guardadas                                                            |
| Pruebas                  | Núcleo, catálogos y base de datos en CI; pantallas en local; lista manual en el celular                                        |
| Varios archivos por tomo | Selector al abrir el tomo, con el español por defecto (adelantado al MVP)                                                      |
| Versión mínima           | Android 14                                                                                                                     |

Llega después, sin descartarse:

| Pieza                                               | Cuándo                                     | Razón                                   |
| --------------------------------------------------- | ------------------------------------------ | --------------------------------------- |
| Tablas de colecciones propias y enlace novela-manga | Con esas funciones                         | Ya están en el diagrama                 |
| Pantallas como módulos propios                      | Si alguna crece mucho                      | Hoy bastan los paquetes dentro de `app` |
| Núcleo compartido con KMP (`shared/`)               | Cuando se construya la web o iOS           | El núcleo ya es Kotlin puro             |
| API en `apps/api/`                                  | Si la sincronización o la web la necesitan | Se decide en esas sesiones              |

## Temas que quedan fuera de este documento

Cada uno se trata en una sesión aparte, según la regla de una sesión por tema:

- **Voces:** motor de voz y voces gratuitas. El módulo `voice` deja el motor enchufable.
- **Sincronización y respaldo:** incluido proteger la colección si se desinstala la app y una posible API en .NET.
- **Versión web:** sus funciones y cómo se construye.
- **Landing:** pendiente, con su propia carpeta en `apps/`.

## Pendientes y datos sin verificar

- La voz en segundo plano ya se probó en el celular del usuario con uno de sus EPUB de fans: leyó un capítulo entero con la pantalla apagada, hizo pausa durante una llamada y respondió a los controles de la notificación.
- Falta confirmar si la voz de Readium funciona igual con PDF. Si no, el PDF de la versión 2 necesitará su propia extracción de texto.
- La revisión de carpetas se midió el 22-12-2026 en el celular del usuario: 124 archivos nuevos de 1 MB tardaron unos 5 segundos, y volver a revisar 125 sin cambios, menos de 2. Falta medir cuánta batería gasta con una colección grande.
- Catálogos, detalles por corregir: si se deshace una aprobación, su consulta espera a la siguiente revisión de carpetas; una portada del catálogo que no se pudo bajar no se vuelve a pedir sola, y una portada equivocada se queda si después se corrige el título a mano.
- Falta comprobar si el código de un EPUB puede salir por WebRTC, que no pasa por el proxy del lector.
- Android conserva el permiso de las carpetas al actualizar la app (probado en el mismo celular). Falta confirmarlo tras reiniciar el celular.
- Los archivos de una nube que solo se pueden leer de corrido, sin saltar al final, no reciben huella y no aparecen en la lista. Falta ver qué servicios lo hacen.
- Room 3.0, que añade soporte web, está en versión de prueba desde marzo de 2026. No afecta al MVP.
- AniList y MangaUpdates dan una portada por serie, no por tomo. Los tomos sin portada propia mostrarían la misma imagen. Decisión de Claude para el MVP: se acepta, porque la portada del EPUB va primero y casi siempre existe. Buscar portadas por tomo en otra fuente queda pendiente.
- El límite de AniList es provisional: lo normal son 90 consultas por minuto. Su uso gratuito es solo para proyectos no comerciales.

Fuentes consultadas el 20-12-2026:

- [Guía de voz de Readium 3.1.2](https://readium.org/kotlin-toolkit/3.1.2/guides/tts)
- [Módulo de voz de Readium](https://readium.org/kotlin-toolkit/3.1.2/api/readium/navigators/media/readium-navigator-media-tts/org.readium.navigator.media.tts/index.html)
- [Reproducción en segundo plano con Media3](https://developer.android.com/media/media3/session/background-playback?hl=en)
- [Room 3.0](https://developer.android.com/blog/posts/modernizing-the-room)
