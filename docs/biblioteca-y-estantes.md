# Biblioteca y estantes

Fecha de redacción: 20-12-2026

Documento de decisiones sobre cómo RaccoonTail reconoce, nombra, agrupa y muestra la colección de libros del usuario. Estado: aprobado por el usuario el 20-12-2026.

## Índice

- [Contexto](#contexto)
- [Objetivo del estante](#objetivo-del-estante)
- [Decisiones](#decisiones)
- [Enfoques del MVP considerados](#enfoques-del-mvp-considerados)
- [Cómo reconoce la app cada libro](#cómo-reconoce-la-app-cada-libro)
- [Importar y revisar](#importar-y-revisar)
- [Títulos y nombres](#títulos-y-nombres)
- [Series, tomos y archivos](#series-tomos-y-archivos)
- [Cómo se ve y se navega el estante](#cómo-se-ve-y-se-navega-el-estante)
- [Dónde viven los archivos y los datos](#dónde-viven-los-archivos-y-los-datos)
- [Alcance del MVP](#alcance-del-mvp)
- [Temas que quedan fuera de este documento](#temas-que-quedan-fuera-de-este-documento)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

## Contexto

Este documento parte de las decisiones aprobadas en [Formatos de archivo](./formatos-de-archivo.md): primero EPUB, luego PDF y CBZ, y un MVP de EPUB con voz básica.

Datos aportados por el usuario:

- Sus archivos suelen tener nombres sin sentido. Ejemplo: un EPUB de light novel llamado `m4k3ine001`, que casi seguro es _Make Heroine ga Oosugiru!_, tomo 1.
- No quiere perder tiempo renombrando archivos.
- Quiere ir sumando poco a poco su colección completa: light novels, manga y otros libros.
- Una mala experiencia previa fue no tener sus libros bien ordenados.
- Lee light novels en español y en inglés, muchas veces traducciones de fans.

## Objetivo del estante

El estante no es solo un lugar donde guardar libros en orden. Su propósito es **dar ganas de seguir leyendo**: que el usuario vea su colección, vea la portada del tomo que sigue y piense "no puedo esperar a ver qué pasa en el siguiente tomo".

Todo lo demás depende de esto. Si la app se equivoca de obra o de tomo, el "siguiente tomo" sale mal y la motivación se pierde. Por eso reconocer bien cada libro y corregirlo con facilidad es la base del tema.

## Decisiones

1. El estante muestra **solo los libros que el usuario tiene**. No se muestran huecos de tomos que faltan. La consulta en internet sirve para reconocer y nombrar lo importado, no para llenar el estante.
2. La app **no toca los archivos del usuario**: no los renombra, no los mueve y no escribe dentro de ellos. Los datos correctos se guardan aparte.
3. El título principal es el **japonés romanizado** (por ejemplo, _Make Heroine ga Oosugiru!_). Un ajuste general permite mostrar el **título en español cuando exista**. Precisado por el usuario el 22-12-2026: lo que importa es **reconocer la serie**, y muchas se conocen por su nombre en inglés (_Classroom of the Elite_). Por eso se ven dos nombres, el romanizado y otro, y en cada serie se puede elegir cuál va primero. El título en español deja de ser prioritario.
4. Al importar, el usuario **revisa antes de que nada entre al estante**. La app propone y el usuario aprueba o corrige.
5. Existe una opción **"Identificar libro"** para buscar a mano en el catálogo y elegir obra, formato y tomo, sin depender de los datos que traiga el archivo. Sirve al importar y para corregir después.
6. La light novel y el manga de una misma obra son **series separadas**, enlazadas entre sí.
7. La app tiene un **Inicio** con "Continúa leyendo" y dos secciones: **Libros** (light novels y otros libros) y **Manga**. Actualizado el 21-12-2026 en [Interfaz y navegación](./interfaz-y-navegacion.md): Inicio y estante son una sola pantalla, y Libros y Manga son pestañas dentro del estante.
8. Cada sección permite **cambiar de vista**. En celular: portadas o lista. La vista de lomos queda para una futura versión web. Ampliado por el usuario el 24-12-2026 en [Diseño del estante](./superpowers/specs/2026-12-24-estante-design.md): cuatro vistas (por serie, cuadrícula, solo portadas y lista), y los tomos ya leídos se ven de lomo. Un estante hecho solo de lomos sigue siendo de la web.
9. Habrá **colecciones propias** creadas por el usuario, además de las series. Precisado el 24-12-2026: **favorito** no es una colección, sino una marca de la serie o del libro suelto, y entra en el MVP.
10. El autor es una **opción de filtro**.
11. La app **lee los archivos desde las carpetas del usuario**, sin copiarlos.
12. Un mismo tomo en varios idiomas o formatos es **un solo tomo con varios archivos**.
13. El MVP de la biblioteca incluye **propuestas automáticas** de obra, tomo y portada (enfoque B).
14. Nada de lo propuesto se descarta: el MVP solo define qué llega primero.

## Enfoques del MVP considerados

| Enfoque                                        | Qué incluye                                                                                                                                | A cambio de                                                | Resultado                                           |
| ---------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------ | ---------------------------------------------------------- | --------------------------------------------------- |
| A. Biblioteca básica con identificación manual | Lee la carpeta, toma título, autor y portada del EPUB, y deja corregir con "Identificar libro"                                             | Cada archivo con nombre feo hay que buscarlo a mano        | Descartado para el MVP                              |
| B. Biblioteca con propuestas automáticas       | Lo de A, más una búsqueda automática en el catálogo por cada archivo nuevo, que propone obra, tomo y portada. Incluye el título en español | Más trabajo de construcción por la lógica de adivinar      | **Elegido**: cumple el objetivo de no perder tiempo |
| C. Sin internet, con títulos escritos a mano   | Solo datos del archivo y edición manual                                                                                                    | Contradice el motivo del tema: consultar el título oficial | Descartado                                          |

## Cómo reconoce la app cada libro

### Qué datos trae cada formato

| Formato | Datos que suele traer dentro                                | De qué más se puede deducir                        |
| ------- | ----------------------------------------------------------- | -------------------------------------------------- |
| EPUB    | Título, autor, portada y, a veces, serie y número de tomo   | Nombre del archivo y de la carpeta                 |
| PDF     | Casi nada; a veces un título en las propiedades del archivo | Nombre del archivo y de la carpeta; primera página |
| CBZ     | Nada en la mayoría de los casos                             | Nombre del archivo y de la carpeta; primera imagen |

En los cinco EPUB de fans del usuario vinieron completos y coherentes (ver pendientes). En otros pueden faltar o estar mal, así que no bastan como única fuente.

### Pistas que usa la propuesta automática

1. Los datos internos del archivo, si existen.
2. El nombre del archivo, por ejemplo `m4k3ine001`, que daría "makeine" y tomo 1.
3. El nombre de la carpeta que lo contiene.

Cómo se combinan (construido el 22-12-2026; el porqué está en el [Diseño de la importación](./superpowers/specs/2026-12-22-importacion-y-reconocimiento-design.md)):

- **Título:** el de la serie interna; si no hay, el título interno; si no, el nombre del archivo; y si no, la carpeta. Se quitan las etiquetas entre corchetes o paréntesis, como `[NL]` o `[Vlady]`.
- **Tomo:** el de la serie interna; si no hay, el del título interno; y si no, el del nombre del archivo.
- **Si el nombre del archivo dice otro tomo,** mandan la serie y el título internos cuando coinciden entre sí. Los nombres pueden contar los tomos de otra manera: `Youzitsu Vol 15` es por dentro el tomo 4 de _COTE 2nd Year_.
- **Por comprobar:** si las pistas se contradicen, falta el tomo de una serie o el título sale solo de la carpeta, el libro no se aprueba junto con los demás hasta que el usuario lo corrige o lo confirma.
- **Otros títulos:** la serie recuerda todos los que traen sus archivos, y un tomo nuevo la encuentra por cualquiera de ellos.

Con esas pistas la app busca en el catálogo y propone una obra, un tomo y una portada.

### De dónde consulta los títulos

Construido y comprobado el 22-12-2026. Los límites y condiciones de cada catálogo están en el [Diseño de los catálogos en línea](./superpowers/specs/2026-12-22-catalogos-en-linea-design.md).

| Tipo de libro        | Fuentes gratuitas     | Qué aportan                                                                       |
| -------------------- | --------------------- | --------------------------------------------------------------------------------- |
| Light novels y manga | AniList, MangaUpdates | Título romanizado, japonés, inglés y otros nombres conocidos (a veces en español) |
| Otros libros         | Open Library          | Título, autor, portada e ISBN                                                     |

### Casos de coincidencia

| Caso                   | Qué hace la app                                                                                                |
| ---------------------- | -------------------------------------------------------------------------------------------------------------- |
| Una coincidencia clara | La propone en la lista de revisión                                                                             |
| Varias coincidencias   | Muestra las opciones con portada, formato (light novel o manga) y año; el usuario elige                        |
| Ninguna coincidencia   | El usuario la busca con "Identificar libro" o completa los datos a mano                                        |
| Sin internet           | Propone solo con los datos del archivo; el usuario aprueba así o lo deja pendiente para consultar con conexión |

### Identificar libro

Búsqueda manual, independiente de lo que traiga el archivo. Sirve, por ejemplo, para un PDF sin ninguna pista:

1. Desde un libro, en la lista de revisión o en el estante, se abre "Identificar libro".
2. El usuario escribe lo que quiera buscar, por ejemplo "makeine".
3. Ve las coincidencias con portada, formato y año.
4. Elige _Make Heroine ga Oosugiru!_, light novel, y el tomo.
5. La app guarda esos datos. El archivo no se toca.

Propuesta: si se seleccionan varios archivos a la vez, se busca la serie una sola vez y luego se asigna el tomo a cada archivo.

## Importar y revisar

```mermaid
flowchart TD
    A[Archivo nuevo en una carpeta vigilada] --> B[La app lee los datos internos, el nombre del archivo y la carpeta]
    B --> C{Hay internet}
    C -->|Sí| D[Busca en el catálogo y propone obra, tomo y portada]
    C -->|No| E[Propone solo con los datos del archivo]
    D --> F[Lista de revisión]
    E --> F
    F --> G{El usuario revisa}
    G -->|Aprueba| H[Entra al estante]
    G -->|Corrige con Identificar libro| H
    G -->|Lo deja para después| F
```

- Nada entra al estante sin la aprobación del usuario.
- Se puede aprobar de uno en uno o todo junto lo que esté bien.
- La lista de revisión conserva lo que quedó pendiente. Se abre desde un aviso en la pantalla principal (actualizado el 21-12-2026 en [Interfaz y navegación](./interfaz-y-navegacion.md); antes estaba en la sección "Más").

## Títulos y nombres

- **Título principal:** el japonés romanizado.
- **Ajuste general:** mostrar el título en español cuando exista; si no existe, se sigue viendo el romanizado.
- Propuesta: los libros no japoneses muestran su título original, porque la regla del romanizado no aplica.
- Todos los títulos conocidos (romanizado, japonés, inglés, español y el nombre del archivo) se guardan, y la búsqueda encuentra la obra por cualquiera de ellos.
- "Título en español" puede referirse al oficial o al que usa la comunidad de fans. Falta definir cuál se usa cuando solo existe el de fans (ver pendientes).

## Series, tomos y archivos

- Los tomos se agrupan en su serie y se ordenan por número.
- La light novel y el manga de una misma obra son series distintas, con un enlace "también en manga" o "también en novela".
- Un tomo puede tener varios archivos: el mismo tomo en español y en inglés, o en EPUB y en PDF. En el estante se ve un solo tomo. Al abrirlo se elige cuál leer, con el español como idioma preferido por defecto.
- Propuesta: el progreso se guarda por archivo, porque las páginas no coinciden entre idiomas o formatos, y el tomo muestra el progreso del último archivo leído.
- El renombrado solo cambia cómo muestra la app el libro; el archivo real conserva su nombre, que además sirve como pista para volver a reconocerlo.

### Estados de lectura

Propuesta: los estados cambian solos y se pueden cambiar a mano.

| Estado    | Cuándo se asigna                                                                                                                               |
| --------- | ---------------------------------------------------------------------------------------------------------------------------------------------- |
| Pendiente | El tomo no se ha abierto                                                                                                                       |
| Leyendo   | Al abrirlo por primera vez. Actualizado el 21-12-2026 en [Interfaz y navegación](./interfaz-y-navegacion.md): tras 2 minutos de lectura activa |
| Terminado | Al llegar al final. Desde el 24-12-2026, también al leer 2 minutos del tomo siguiente si este pasa del 90 %                                    |

El cambio manual sirve, por ejemplo, para marcar como terminado algo leído en otra app.

### Portadas

Propuesta:

1. Se usa la portada que trae el archivo: en un EPUB la que tiene dentro, en un CBZ la primera imagen y en un PDF la primera página.
2. Si no trae ninguna o se ve mal, se usa la del catálogo al identificar el libro.
3. El usuario puede cambiarla a mano desde "Identificar libro". Ampliado el 24-12-2026: también con "Cambiar portada", en el menú del tomo, donde además puede elegir una imagen del celular. La elegida se conserva ([Diseño de la búsqueda y las portadas](./superpowers/specs/2026-12-24-busqueda-y-portadas-design.md)).

### Lomos

Añadidos el 24-12-2026. Los archivos casi nunca traen una imagen del lomo, así que la app lo dibuja:

- **Color:** el más presente en la portada, con ventaja para los vivos. Se calcula una sola vez y se guarda con el tomo. Sin portada, o sin un color claro, queda en crema.
- **Texto:** el número del tomo y, en los lomos altos, el título en vertical. Va en claro o en oscuro, lo que mejor se lea.
- Se pueden quitar con "Lomos en los leídos": entonces solo se ven portadas.

## Cómo se ve y se navega el estante

Diseñado primero para celular. Que la app sea primero para Android es una preferencia del usuario, no una decisión de plataforma (ver temas fuera de este documento).

### Navegación

> **Reemplazado el 21-12-2026** por [Interfaz y navegación](./interfaz-y-navegacion.md): una sola pantalla principal sin barra inferior, con la revisión anunciada en un aviso y los ajustes en un engranaje. La tabla queda como registro de la propuesta original.

Barra inferior con cuatro secciones, más una búsqueda arriba:

| Elemento | Qué contiene                                                                                    |
| -------- | ----------------------------------------------------------------------------------------------- |
| Inicio   | "Continúa leyendo" y las colecciones propias                                                    |
| Libros   | Light novels y otros libros, con filtros y selector de vista                                    |
| Manga    | Manga, con filtros y selector de vista                                                          |
| Más      | Importar y elegir carpetas, lista de revisión y ajustes (entre ellos, el del título en español) |
| Búsqueda | Lupa en la parte superior; busca en toda la colección por cualquier título                      |

### Inicio

- **Continúa leyendo:** una tarjeta por cada serie en curso, con la portada del tomo actual, la barra de progreso y, asomando detrás, la portada del tomo siguiente si el usuario ya lo tiene, con el texto "Sigue: tomo N". Esta es la pieza que cumple el objetivo del estante.
- Propuesta: las colecciones propias se ven en el Inicio, debajo de "Continúa leyendo".

### Secciones Libros y Manga

- Las series se muestran agrupadas, con sus tomos en orden.
- El tomo siguiente al que se está leyendo se destaca con una faja azul que dice "Sigue" (desde el 24-12-2026; antes, un borde).
- **Filtros:** favoritos, tipo (en Libros, light novel u otros), estado, autor y colección.
- **Vistas:** por serie, cuadrícula, solo portadas y lista en celular. Un estante hecho solo de lomos queda para la versión web.

### Colecciones propias

- El usuario crea grupos como "para releer" y les añade tomos o series enteras.
- Propuesta: una colección puede mezclar libros y manga.

## Dónde viven los archivos y los datos

- **Archivos:** se quedan en las carpetas del usuario. El usuario elige una o varias carpetas y la app las vigila para detectar archivos nuevos, que pasan a la lista de revisión.
- **Archivo movido o borrado fuera de la app:** el tomo queda marcado como "archivo no encontrado" sin perder sus datos, su progreso ni sus marcadores, y se puede volver a enlazar.
- **Datos de la colección** (títulos, series, tomos, estados, colecciones, progreso y portadas elegidas): los guarda la app aparte, nunca dentro de los archivos.
- El respaldo y la sincronización de esos datos son otro tema.

## Alcance del MVP

El MVP de la biblioteca acompaña al MVP de lectura, que solo abre EPUB.

| Área           | Entra en el MVP                                                                                                           |
| -------------- | ------------------------------------------------------------------------------------------------------------------------- |
| Archivos       | Lectura desde las carpetas elegidas, detección de archivos nuevos y aviso de "archivo no encontrado"                      |
| Reconocimiento | Datos internos del EPUB, nombre del archivo y de la carpeta, y búsqueda automática en el catálogo                         |
| Revisión       | Lista de revisión con propuestas, aprobar de uno en uno o todo junto, e "Identificar libro"                               |
| Títulos        | Romanizado como principal y ajuste para mostrar el título en español                                                      |
| Series         | Agrupación por serie y orden por tomo, con un archivo por tomo                                                            |
| Estante        | Inicio con "Continúa leyendo" y tomo siguiente asomando; sección Libros con cuatro vistas, favoritos y los leídos de lomo |
| Estados        | Pendiente, leyendo y terminado, automáticos y editables                                                                   |
| Búsqueda       | Por cualquier título; filtros por tipo y estado                                                                           |
| Portadas       | La del EPUB o la del catálogo, editable                                                                                   |

Llega después, sin descartarse:

| Función                                     | Cuándo               | Razón                                                                    |
| ------------------------------------------- | -------------------- | ------------------------------------------------------------------------ |
| Sección Manga y reconocimiento de PDF y CBZ | Versión 2            | Llega junto con la lectura de PDF y CBZ                                  |
| Colecciones propias y filtro por autor      | Después del MVP      | Ordenan más, pero no impiden ver qué sigue                               |
| Varios archivos por tomo                    | MVP (adelantado)     | Decidido en [Arquitectura](./arquitectura.md): selector al abrir el tomo |
| Enlace entre light novel y manga            | Con la sección Manga | Necesita ambas series en la app                                          |
| Estante hecho solo de lomos                 | Versión web          | No funciona bien en pantallas de celular                                 |

## Temas que quedan fuera de este documento

Cada uno se trata en una sesión aparte, según la regla de una sesión por tema:

- **Plataforma y arquitectura:** el usuario indicó que lo principal es la app para Android, pero la plataforma no se decide aquí.
- **Voces:** motor de voz y voces gratuitas.
- **Sincronización y respaldo:** incluido el respaldo de los datos de la colección.

## Pendientes y datos sin verificar

- Ningún catálogo marca cuáles de sus títulos están en español: llegan mezclados con los demás nombres. Falta decidir cómo reconocerlos si se retoma el ajuste de título en español.
- MangaUpdates tampoco dice el idioma de sus otros nombres, así que el segundo nombre de una serie puede salir en un idioma que el usuario no lee. Se puede cambiar cuál va primero.
- Falta decidir qué título en español se muestra cuando solo existe el de una traducción de fans.
- Datos internos, probados el 22-12-2026 con cinco EPUB reales de dos obras y dos grupos de traducción: los cinco traían título, autor, serie, tomo, idioma y portada, y quedaron en sus dos series en el orden correcto. Son pocos y de grupos cuidadosos: falta ver otros.
- Nombres de archivo de esos cinco: el tomo se deduce en todos, pero en dos no es el de la serie interna. El título cambia de un archivo a otro ("Makeine", "Makiene", "¡Demasiadas Heroína Perdedoras!"), así que solo con los nombres no quedarían agrupados. La carpeta tampoco es segura: dos libros estaban en la de otra serie.
- Falta definir cómo se ordenan los otros libros que no pertenecen a una serie.
- Falta definir si las web novels y los capítulos sueltos se agrupan como tomos de una serie (pendiente heredado de [Formatos de archivo](./formatos-de-archivo.md)).
