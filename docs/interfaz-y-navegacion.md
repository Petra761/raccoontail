# Interfaz y navegación

Fecha de redacción: 21-12-2026

Documento de decisiones sobre cómo se ve y se estructura la app de Android de RaccoonTail: qué vistas tiene, qué botones hay en cada una, cómo se pasa de una a otra y en qué se apoya cada decisión. Los wireframes son de baja fidelidad: muestran estructura, no colores ni tipografía finales; el aspecto está en los [mockups](./diagramas/mockups/README.md). Estado: aprobado por el usuario el 21-12-2026.

## Índice

- [Contexto](#contexto)
- [Decisiones](#decisiones)
- [Cómo se validó](#cómo-se-validó)
- [Enfoques considerados](#enfoques-considerados)
- [Mapa de navegación](#mapa-de-navegación)
- [Inventario de vistas](#inventario-de-vistas)
- [Pantalla principal](#pantalla-principal)
- [Estante, filtros y búsqueda](#estante-filtros-y-búsqueda)
- [Serie y tomo](#serie-y-tomo)
- [Revisión](#revisión)
- [Identificar libro](#identificar-libro)
- [Ajustes](#ajustes)
- [Lector](#lector)
- [Voz](#voz)
- [Cargas y estados vacíos](#cargas-y-estados-vacíos)
- [Reglas de construcción](#reglas-de-construcción)
- [Cambios a documentos aprobados](#cambios-a-documentos-aprobados)
- [Alcance del MVP](#alcance-del-mvp)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

## Contexto

Este documento parte de las decisiones aprobadas en [Formatos de archivo](./formatos-de-archivo.md), [Biblioteca y estantes](./biblioteca-y-estantes.md), [Arquitectura](./arquitectura.md) y [Voces](./voces.md). El esqueleto de la app en `apps/android/` tiene una barra inferior con Inicio, Libros y Más; este documento la reemplaza (ver [Cambios a documentos aprobados](#cambios-a-documentos-aprobados)).

Datos aportados por el usuario:

- La estructura no puede basarse en su gusto: cada decisión debe estar validada con guías o estudios, y él da el visto bueno final.
- Le ha pasado abrir un tomo solo para ver las ilustraciones y que la app lo marque como empezado.
- Descarga a veces una mejor traducción de un tomo que ya tiene y quiere reemplazar el archivo anterior.
- Quiere dejar preparada la app para cambiar de idioma más adelante, sin que sea difícil de añadir.

Los wireframes en PNG están en [docs/diagramas/wireframes/](./diagramas/wireframes/), generados desde sus fuentes HTML (ver [Cómo regenerar los wireframes](./diagramas/wireframes/README.md)). Los números en círculo de cada wireframe corresponden a las filas de las tablas de este documento.

## Decisiones

1. La app tiene **una sola pantalla principal, sin barra inferior**: "Continúa leyendo" arriba y el estante completo debajo. La lupa y el engranaje de ajustes van en la barra superior.
2. La **lista de revisión se anuncia en la pantalla principal** con un aviso ("3 libros nuevos para revisar") que solo aparece cuando hay pendientes. Si no hay libros nuevos pero sí sugerencias, dice "2 sugerencias para tus series".
3. Cuando llegue el manga (versión 2), el estante tendrá **pestañas Todo, Libros y Manga** dentro de la misma pantalla (opción A1). La barra inferior queda para cuando haya tres destinos de igual peso.
4. En el estante, **cada serie ocupa una fila con las portadas que caben sin deslizar** (4 en el celular del usuario) y, si hay más tomos, un botón **"+N"** que abre la ficha de la serie. El nombre de la serie también abre la ficha. Ampliado el 24-12-2026: delante de las portadas van, de lomo, hasta 5 tomos leídos, y todos están de pie sobre una repisa ([Diseño del estante](./superpowers/specs/2026-12-24-estante-design.md)).
5. La fila muestra **el tomo que se está leyendo y los siguientes**; si la serie no se empezó, los primeros; si se terminó, los últimos. Cada portada lleva su número. Ampliado el 24-12-2026: el tomo en lectura lleva una faja con el porcentaje, y el siguiente, una azul con "Sigue". Con "Lomos en los leídos" apagado solo se ven portadas.
6. Tocar la **portada de un tomo abre el lector directamente**, también si el tomo está pendiente.
7. Un tomo pasa a **"Leyendo" tras 2 minutos de lectura activa**: pantalla encendida y al menos un cambio de página en el último minuto, o la voz sonando. Antes de eso la posición se guarda, pero el tomo no entra a "Continúa leyendo".
8. La **ficha de serie** lista todos los tomos con su estado, progreso e idiomas, y es donde se controlan los estados.
9. Las acciones de un tomo están en su **menú de tres puntos**, en la ficha. Cambiado el 24-12-2026: en el estante no caben los tres puntos y el menú se abre al **mantener pulsada** la portada; TalkBack lo ofrece como acción.
10. El menú del tomo incluye **"Marcar terminados hasta aquí"**.
11. Un tomo con varios archivos **pregunta cuál leer solo la primera vez**; después abre el último archivo leído. Se cambia desde el menú del tomo o desde el lector.
12. Existe **"Ignorar archivo"**: la app recuerda el archivo por su huella y no vuelve a proponerlo. Los ignorados se ven y se recuperan en Ajustes. El archivo nunca se toca.
13. Una **copia exacta** de un archivo ya presente solo ofrece "Ignorar copia".
14. Si llega un archivo distinto de un tomo que ya existe, se elige entre **"Agregar"** (otro archivo del mismo tomo) y **"Reemplazar"** (el anterior pasa a ignorados). Se resalta "Reemplazar" si el idioma coincide y "Agregar" si no. Reemplazar pide confirmación.
15. Al reemplazar, el **estado del tomo se conserva**, el **progreso pasa al mismo porcentaje** y los **marcadores se quedan con el archivo anterior**. La confirmación lo dice.
16. **"Quitar de la biblioteca"** (en la ficha de serie) manda sus archivos a ignorados y **borra el progreso, los marcadores y los estados** de esa serie, tras una confirmación que lo explica.
17. La **revisión agrupa por serie**: los archivos de una misma serie se aprueban de una vez. "Aprobar los listos" solo aprueba propuestas claras, y después de aprobar se puede **deshacer**.
18. Los libros que **no se pueden abrir** (DRM o dañados) se detectan en la revisión y se pueden ignorar.
19. El **logo animado** se usa como indicador de carga solo en **esperas de pantalla completa de 1 segundo o más**; si el avance se puede medir, va con una barra y un contador. Con "reducir movimiento", el logo queda quieto. Desde el 29-12-2026, el progreso de la primera revisión es una repisa que se llena de libros, y al abrir un libro el logo lleva el color de la obra.
20. La **voz se controla también fuera de la app**, en la notificación y la pantalla de bloqueo, con frase anterior, pausa, frase siguiente, velocidad y detener. No se muestra barra de progreso.
21. La app queda **preparada para varios idiomas** desde el MVP: todos los textos en recursos de Android. El selector "Idioma de la app" aparece cuando haya un segundo idioma y usa el de Android.
22. El ajuste "Mostrar título en español" se renombra a **"Títulos de los libros: original o en español"**, para no confundirlo con el idioma de la app.
23. **El estado automático solo avanza, nunca retrocede:** de Pendiente a Leyendo (2 minutos de lectura activa) y de Leyendo a Terminado (al llegar al final). Ampliado el 24-12-2026: también termina si pasa del 90 % y se lee el tomo siguiente durante 2 minutos, porque los libros suelen cerrarse en los créditos; no si el usuario lo puso en Leyendo a mano. Saltar al final desde el índice no lo termina mientras se pueda volver. Un tomo marcado a mano como Terminado sigue así aunque se abra. Si se vuelve a poner en Pendiente para releerlo, avanza solo de nuevo.
24. **Los libros que no son de una serie** se muestran juntos en una sección "Libros sueltos" al final del estante, en cuadrícula. Por dentro, cada uno es una serie de un solo tomo.
25. **El estante se ordena por última actividad:** arriba la serie leída o importada más recientemente. Un menú de orden en la barra del estante permite cambiar a orden alfabético.
26. **Toda la app usa piezas de libro propias**, y no los controles de Material tal como vienen: faja, cinta, solapas, escaparates, cajas, mueble. Lo que pertenece a una obra toma los colores de su portada; donde hay varias o ninguna, los de la app. Decidido el 29-12-2026 ([Diseño del estilo de la app](./superpowers/specs/2026-12-29-estilo-de-la-app-design.md)).
27. **Las animaciones explican lo que pasa:** de dónde sale un libro, adónde va y qué se puede deshacer. Una animación nunca decide un dato ni cambia adónde se llega, y con "Quitar animaciones" todo es inmediato.

Decisiones de Claude, sin objeción del usuario (otras más pequeñas están en las tablas de cada vista):

- "Continúa leyendo" se desliza de lado, para no empujar el estante fuera de la pantalla.
- El mini reproductor aparece fuera del lector mientras la voz suena.
- Al terminar un tomo se muestra la portada del siguiente con "Empezar tomo N".
- Sin pantallas de bienvenida: la primera vez, el estante vacío explica qué hacer.
- La vista de lista del estante muestra una fila por serie: portada pequeña, nombre, por dónde va ("Tomo 2 de 8") y una flecha a la ficha.
- El mini reproductor (V28) aparece en todas las pantallas menos en el lector, por eso va en la estructura común de la app y no en una sola pantalla.
- Si la voz lee el libro A y se abre el libro B, "Escuchar" en B pasa la voz a B; A conserva su posición. Cambiado el 24-12-2026: el lector de B no muestra el mini reproductor de A.
- La app no se bloquea en vertical. En horizontal se ve sin optimizar, y al girar no se pierde el estado.

## Cómo se validó

Cada decisión se contrastó con estas fuentes. Las heurísticas de Nielsen se citan por número en las tablas.

| Fuente                                                         | Qué aporta a este documento                                                                                                             |
| -------------------------------------------------------------- | --------------------------------------------------------------------------------------------------------------------------------------- |
| Guía de navegación de Material 3 (Google)                      | La barra inferior es para 3 a 5 destinos de igual importancia; con menos de 3 no se recomienda. Las pestañas agrupan un mismo contenido |
| Estudio de navegación escondida de Nielsen Norman Group (2016) | Esconder opciones en un menú hace que se usen menos y que encontrarlas tarde más, un 15 % en celular                                    |
| 10 heurísticas de usabilidad de Nielsen                        | Criterio de revisión de cada vista                                                                                                      |
| Límites de tiempo de respuesta de Nielsen (0,1, 1 y 10 s)      | Cuándo mostrar un indicador de carga y cuándo un avance medible                                                                         |
| Artículo de Nielsen Norman Group sobre la bienvenida en apps   | Evitar tutoriales iniciales y hacer que la interfaz se explique sola                                                                    |
| Guía de controles multimedia de Android                        | Qué se puede mostrar en la notificación y la pantalla de bloqueo                                                                        |
| Guía de idiomas por app de Android                             | Selector de idioma del sistema desde Android 13                                                                                         |
| Play Books, Kindle y Mihon                                     | Comparación: sus pestañas responden a tienda o descargas, que RaccoonTail no tiene                                                      |

Las 10 heurísticas, con el número con que se citan:

| N.º | Heurística                                  |
| --- | ------------------------------------------- |
| 1   | Visibilidad del estado del sistema          |
| 2   | Coincidencia con el mundo real              |
| 3   | Control y libertad del usuario              |
| 4   | Consistencia y estándares                   |
| 5   | Prevención de errores                       |
| 6   | Reconocer antes que recordar                |
| 7   | Flexibilidad y eficiencia de uso            |
| 8   | Diseño estético y minimalista               |
| 9   | Ayudar a reconocer y recuperarse de errores |
| 10  | Ayuda y documentación                       |

### Tareas por frecuencia

La estructura se ordenó según lo que el usuario hace más a menudo:

| Tarea                             | Frecuencia                    | Toques desde la pantalla principal |
| --------------------------------- | ----------------------------- | ---------------------------------- |
| Seguir leyendo o escuchando       | A diario                      | 1                                  |
| Elegir otro libro de la colección | De vez en cuando              | 1                                  |
| Aprobar libros nuevos             | Cada vez que se copian libros | 1                                  |
| Cambiar carpetas o ajustes        | Casi nunca                    | 1                                  |

El 80 % del tiempo se pasa dentro del lector.

## Enfoques considerados

### Estructura principal

| Enfoque                                | A cambio de                                                                 | Resultado                                                |
| -------------------------------------- | --------------------------------------------------------------------------- | -------------------------------------------------------- |
| A. Una pantalla principal, sin barra   | Cambiar el esqueleto ya construido, que tiene barra inferior                | **Elegido**: menos toques y cumple la guía de Material 3 |
| B. Inicio, Biblioteca y Revisión       | Una pestaña de revisión casi siempre vacía y de distinto peso que las demás | Descartado                                               |
| C. Inicio, Libros y Más (el esqueleto) | "Más" es un cajón escondido y los libros se repiten en dos pestañas         | Descartado                                               |

### Manga en la versión 2

| Enfoque                                   | A cambio de                                                      | Resultado                                                               |
| ----------------------------------------- | ---------------------------------------------------------------- | ----------------------------------------------------------------------- |
| A1. Pestañas Todo, Libros y Manga         | Ninguno importante                                               | **Elegido**: novela y manga son el mismo contenido agrupado distinto    |
| A2. Barra inferior Inicio, Libros y Manga | "Continúa leyendo" separado del estante; dos toques para cambiar | Queda abierto si novela y manga llegan a usarse como dos apps distintas |

### Qué abre tocar un tomo

| Enfoque                                                       | Resultado                                               |
| ------------------------------------------------------------- | ------------------------------------------------------- |
| A. El lector siempre                                          | Descartado: la ficha quedaría escondida                 |
| B. Siempre la ficha de serie                                  | Descartado: un toque de más para la tarea más frecuente |
| C. La portada abre el lector; el nombre y "+N" abren la ficha | **Elegido**                                             |

### Cuándo un tomo pasa a "Leyendo"

| Enfoque                          | Problema                                                                                        | Resultado   |
| -------------------------------- | ----------------------------------------------------------------------------------------------- | ----------- |
| Al abrirlo                       | Mirar las ilustraciones lo marca como empezado                                                  | Descartado  |
| Tras pasar N páginas             | En EPUB las páginas cambian con el tamaño de letra, y las ilustraciones iniciales suman páginas | Descartado  |
| Tras N minutos abierto           | Dejarlo abierto sobre la mesa contaría                                                          | Descartado  |
| Tras 2 minutos de lectura activa | Ninguno conocido; el valor se ajusta probando                                                   | **Elegido** |

## Mapa de navegación

```mermaid
flowchart TD
    P[Pantalla principal]
    PV[Primera vez] -->|Elegir carpeta| SC[Selector de carpetas de Android] --> PR[Primera revisión en curso] --> P
    P -->|Lupa| B[Búsqueda]
    P -->|Engranaje| AJ[Ajustes]
    P -->|Aviso de revisión| R[Revisión]
    P -->|Filtros| FI[Hoja de filtros]
    P -->|Vista y orden| VO[Hoja de vista y orden]
    P -->|Nombre de serie, lomos o +N| F[Ficha de serie]
    P -->|Mantener pulsada una portada| MT[Menú del tomo]
    P -->|Tarjeta de Continúa leyendo o portada| L[Lector]
    P -->|Mini reproductor| L
    B --> F
    B --> L
    B -->|Coincide un libro en revisión| R
    F -->|Seguir con el tomo N o fila de tomo| L
    F -->|Tres puntos de un tomo| MT[Menú del tomo]
    F -->|Tres puntos de la serie| ID[Identificar libro]
    MT --> ID
    MT -->|Cambiar portada| CP[Cambiar portada]
    CP -->|Elegir imagen| SI[Selector de fotos de Android]
    MT -->|Ver la serie| F
    MT -->|Elegir archivo| SA[Selector de archivo]
    MT -->|Volver a enlazar| SF[Selector de archivos de Android]
    R -->|Ver tomos| G[Grupo en revisión]
    R -->|Elegir o Identificar| ID
    R -->|Reemplazar| CR[Confirmar reemplazo]
    ID -->|No aparece| CM[Completar a mano]
    AJ --> CA[Carpetas]
    AJ --> IG[Archivos ignorados]
    AJ --> LI[Versión y licencias]
    AJ -->|Voz del sistema| TTS[Ajustes de voz de Android]
    IG -->|Recuperar| R
    CA -->|Agregar o volver a elegir| SC
    N[Notificación y pantalla de bloqueo] --> L
```

Dentro del lector:

```mermaid
flowchart TD
    L[Lector]
    L -->|Primera vez en un tomo con varios archivos| SA[Selector de archivo] --> L
    L -->|Falta el archivo| NE[Archivo no encontrado]
    L -->|Índice| IN[Índice y marcadores]
    L -->|Apariencia| AP[Hoja de apariencia]
    L -->|Escuchar| V[Controles de voz]
    V -->|Falta la voz del idioma| NV[Voz no disponible]
    L -->|Tocar una ilustración| VI[Visor de ilustración]
    L -->|Llegar al final| FT[Fin del tomo]
    FT -->|Empezar tomo N| L
    FT -->|Volver a la biblioteca| P[Pantalla principal]
```

## Inventario de vistas

| Código | Vista                     | Tipo                           | Cómo se llega                                          |
| ------ | ------------------------- | ------------------------------ | ------------------------------------------------------ |
| V01    | Pantalla principal        | Pantalla                       | Al abrir la app                                        |
| V02    | Primera vez               | Estado de V01                  | Al abrir la app sin carpetas                           |
| V03    | Primera revisión en curso | Estado de V01                  | Tras elegir la primera carpeta                         |
| V04    | Carpeta sin EPUB          | Estado de V01                  | La carpeta elegida no tiene libros                     |
| V05    | Hoja de filtros           | Hoja inferior                  | Filtros del estante                                    |
| V06    | Búsqueda                  | Pantalla                       | Lupa                                                   |
| V07    | Ficha de serie            | Pantalla                       | Nombre de serie, "+N" o resultado de búsqueda          |
| V08    | Menú del tomo             | Hoja inferior                  | Tres puntos en la ficha o mantener pulsada una portada |
| V09    | Selector de archivo       | Hoja inferior                  | Primera apertura de un tomo con varios archivos        |
| V10    | Archivo no encontrado     | Diálogo                        | Abrir un tomo cuyo archivo falta                       |
| V11    | Revisión                  | Pantalla                       | Aviso de revisión                                      |
| V12    | Grupo en revisión         | Pantalla                       | "Ver tomos" de un grupo                                |
| V13    | Confirmar reemplazo       | Diálogo                        | "Reemplazar" en la revisión                            |
| V14    | Identificar libro: buscar | Pantalla                       | Revisión, ficha de serie o menú del tomo               |
| V15    | Identificar libro: tomo   | Pantalla                       | Elegir un resultado en V14                             |
| V16    | Completar a mano          | Pantalla                       | "¿No aparece?" en V14                                  |
| V17    | Ajustes                   | Pantalla                       | Engranaje                                              |
| V18    | Carpetas                  | Pantalla                       | Ajustes                                                |
| V19    | Archivos ignorados        | Pantalla                       | Ajustes                                                |
| V20    | Versión y licencias       | Pantalla                       | Ajustes                                                |
| V21    | Lector                    | Pantalla                       | Portada, tarjeta de "Continúa leyendo" o ficha         |
| V22    | Índice y marcadores       | Pantalla                       | Lector                                                 |
| V23    | Hoja de apariencia        | Hoja inferior                  | Lector                                                 |
| V24    | Visor de ilustración      | Pantalla                       | Tocar una ilustración                                  |
| V25    | Fin del tomo              | Pantalla                       | Llegar al final del tomo                               |
| V26    | Controles de voz          | Barra en el lector             | "Escuchar"                                             |
| V27    | Voz no disponible         | Diálogo                        | "Escuchar" sin la voz del idioma                       |
| V28    | Mini reproductor          | Barra en todas menos el lector | Salir del lector con la voz sonando                    |
| V29    | Notificación y bloqueo    | Fuera de la app (de Android)   | Voz sonando                                            |
| V30    | Quitar de la biblioteca   | Diálogo                        | Tres puntos de la ficha de serie                       |
| V31    | Quitar carpeta            | Diálogo                        | Tres puntos de una carpeta                             |
| V32    | Hoja de vista y orden     | Hoja inferior                  | Botón de vista del estante                             |
| V33    | Cambiar portada           | Hoja inferior                  | Menú del tomo                                          |
| V34    | Respaldo                  | Pantalla                       | Cajón "Respaldo" de Ajustes                            |
| V35    | Antes de sumar            | Diálogo                        | Elegir un respaldo, en V34 o en V02                    |
| V36    | No es un respaldo         | Diálogo                        | Elegir un archivo que no sirve                         |
| V37    | Usar otro archivo         | Diálogo                        | "Volver a enlazar" (V10) con un archivo distinto       |

Partes de Android que no necesitan diseño propio: la pantalla de arranque (usa el icono; podrá usar el logo animado), el selector de carpetas y de archivos, y los ajustes de voz del sistema. Las notificaciones de reproducción no necesitan pedir el permiso de notificaciones.

## Pantalla principal

![Pantalla principal, primera vez, primera revisión y carpeta sin EPUB](./diagramas/wireframes/01-pantalla-principal.png)

| #   | Elemento               | Qué hace                                                                                                                                                                                                    | Por qué así                                                                                             |
| --- | ---------------------- | ----------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------- |
| 1   | Lupa                   | Abre la búsqueda (V06)                                                                                                                                                                                      | Lugar estándar de Android                                                                               |
| 2   | Engranaje              | Abre Ajustes (V17)                                                                                                                                                                                          | Se usa poco: no merece una pestaña (Material 3)                                                         |
| 3   | Aviso de revisión      | "N libros nuevos para revisar" o, si no hay, "N sugerencias para tus series"; abre la revisión (V11). Solo aparece si hay pendientes                                                                        | Heurística 1                                                                                            |
| 4   | Continúa leyendo       | Una tarjeta por serie en curso: los lomos anteriores, el tomo actual de frente con el porcentaje en su faja y el siguiente más pequeño ("Sigue"). Tocarla abre el lector donde se quedó. Se desliza de lado | Ya decidido en [Biblioteca y estantes](./biblioteca-y-estantes.md); 1 toque para la tarea más frecuente |
| 5   | Vista y orden          | Abre una hoja con cuatro vistas (por serie, cuadrícula, solo portadas y lista), el orden (última actividad o alfabético) y "Lomos en los leídos". Las elecciones se recuerdan                               | Heurística 7: cada quien mira su colección a su manera                                                  |
| 6   | Filtros                | Abre la hoja de filtros (V05). Los filtros activos se ven como etiquetas bajo el título                                                                                                                     | Heurística 1                                                                                            |
| 7   | Nombre de la serie     | Abre la ficha de serie (V07)                                                                                                                                                                                | Siempre existe, aunque la serie tenga pocos tomos                                                       |
| 8   | Portada de un tomo     | Abre el lector; mantenerla pulsada, su menú (V08). El siguiente por leer lleva una faja azul con "Sigue"; un icono avisa si falta el archivo                                                                | Ya decidido                                                                                             |
| 9   | Mini reproductor (V28) | Pausa y cierra la voz; tocar el resto abre el lector en la frase que se lee                                                                                                                                 | La voz sigue sonando fuera del lector: debe poder pararse sin buscar la notificación                    |
| 10  | Primera vez (V02)      | Estante vacío con "Elegir carpeta"; abre el selector de carpetas de Android                                                                                                                                 | Nielsen Norman Group: sin tutoriales iniciales                                                          |
| 11  | Primera revisión (V03) | Una repisa que se llena de libros, con el logo animado al lado, y "40 de 124 libros". Se puede salir: sigue en segundo plano                                                                                | Heurística 1 y límite de 10 s                                                                           |
| 12  | Carpeta sin EPUB (V04) | Explica que no hay EPUB y ofrece elegir otra carpeta                                                                                                                                                        | Heurística 9                                                                                            |

"Continúa leyendo" sigue las reglas de [Arquitectura](./arquitectura.md): una serie aparece si tiene un tomo en "Leyendo" o si su último tomo terminado tiene un siguiente en el estante. Si no hay ninguna serie en curso, la sección no se muestra.

## Estante, filtros y búsqueda

![Fila por serie, hoja de filtros y búsqueda](./diagramas/wireframes/02-estante-y-busqueda.png)

| #   | Elemento              | Qué hace                                                                                                                                                                                                                                                                                             | Por qué así                                                                                                        |
| --- | --------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------ |
| 1   | Fila de la serie      | Los últimos leídos, de lomo, y las portadas que caben sin deslizar, cada una con su número de tomo. Tocar los lomos abre la ficha: uno solo es muy estrecho para el dedo                                                                                                                             | Filas de largo fijo se recorren rápido con la vista; la fila no se desliza para no competir con "Continúa leyendo" |
| 2   | Botón "+N"            | Abre la ficha de serie. Solo aparece si hay más tomos de los que caben                                                                                                                                                                                                                               | Heurística 6: un botón visible se descubre mejor que un nombre tocable                                             |
| 3   | Ventana de tomos      | Muestra el tomo en curso y los siguientes; si no se empezó, los primeros; si se terminó, los últimos                                                                                                                                                                                                 | El objetivo del estante es ver qué sigue                                                                           |
| 4   | Hoja de filtros (V05) | Favoritos, tipo (light novel u otros) y estado. "Quitar filtros" y "Ver N", con el número de series que quedan. No se recuerdan al cerrar la app, para que no parezca que faltan libros. El filtro por autor llega después del MVP, como decidió [Biblioteca y estantes](./biblioteca-y-estantes.md) | Ya decidido; el número evita aplicar un filtro que deja el estante vacío (heurística 5)                            |
| 5   | Campo de búsqueda     | Busca mientras se escribe; la X borra                                                                                                                                                                                                                                                                | Barra de búsqueda de Material 3                                                                                    |
| 6   | Resultado de serie    | Abre la ficha. Dice con qué título coincidió                                                                                                                                                                                                                                                         | Heurística 6: se entiende por qué aparece aunque el título mostrado sea otro                                       |
| 7   | Resultado de tomo     | Abre el lector en ese tomo                                                                                                                                                                                                                                                                           | Atajo cuando se busca algo concreto                                                                                |
| 8   | Aviso de revisión     | Si un libro sin aprobar coincide, lo dice y lleva a la revisión                                                                                                                                                                                                                                      | Evita el "copié el libro y no aparece"                                                                             |
| 9   | Búsquedas recientes   | Con el campo vacío; cada una se puede borrar                                                                                                                                                                                                                                                         | Patrón de Material 3                                                                                               |
| 10  | Sin resultados        | "No hay nada con 'xyz' en tu biblioteca" y una pista                                                                                                                                                                                                                                                 | Heurística 9                                                                                                       |
| 11  | Hoja de vista (V32)   | Por serie, cuadrícula, solo portadas o lista. En las tres últimas, cada serie ocupa un lugar, con la portada del tomo por el que se va                                                                                                                                                               | Heurística 7                                                                                                       |
| 12  | Lomos en los leídos   | Encendido, lo leído se ve de lomo; apagado, solo hay portadas                                                                                                                                                                                                                                        | Pedido por el usuario: hay quien prefiere ver solo portadas                                                        |
| 13  | Orden                 | Última actividad o alfabético                                                                                                                                                                                                                                                                        | Decisión 25                                                                                                        |

La búsqueda se construyó el 24-12-2026. Qué coincide y qué se muestra está en [Diseño de la búsqueda y las portadas](./superpowers/specs/2026-12-24-busqueda-y-portadas-design.md).

La búsqueda cubre solo la biblioteca, por cualquier título conocido de la serie (romanizado, japonés, inglés, español) y por el nombre del archivo, como ya decidió [Biblioteca y estantes](./biblioteca-y-estantes.md).

## Serie y tomo

![Ficha de serie, menú del tomo, selector de archivo y archivo no encontrado](./diagramas/wireframes/03-serie-y-tomo.png)

| #   | Elemento                     | Qué hace                                                                                                                                         | Por qué así                                                          |
| --- | ---------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------ | -------------------------------------------------------------------- |
| 1   | Barra superior de la ficha   | Atrás. Corazón: marca la serie como favorita. Tres puntos: Identificar serie, Marcar toda la serie como terminada, Quitar de la biblioteca (V30) | Lo que afecta a la serie va arriba; lo de cada tomo, en su fila      |
| 2   | Cabecera                     | El tomo actual de frente, entre los lomos de los demás. Debajo, título principal, otro título, autor, tipo y "N de M terminados"                 | Ya decidido (título romanizado o en español según el ajuste)         |
| 3   | Seguir con el tomo N         | Abre el lector en el tomo que toca                                                                                                               | La acción principal de la ficha                                      |
| 4   | Fila de un tomo              | Tocarla abre el lector. Muestra estado, progreso, idiomas y si falta el archivo. Tres puntos abren el menú (V08)                                 | Lista vertical: todo se lee sin abrir nada (heurística 1)            |
| 5   | Estado                       | Pendiente, Leyendo o Terminado con un toque                                                                                                      | Ya decidido: automático y editable                                   |
| 6   | Marcar terminados hasta aquí | Marca este tomo y los anteriores                                                                                                                 | Heurística 7: una serie leída en otra app se pone al día en un toque |
| 7   | Elegir archivo               | Abre el selector de archivo (V09). Solo si el tomo tiene más de un archivo                                                                       | Ya decidido                                                          |
| 8   | Identificar libro            | Abre V14 para este tomo                                                                                                                          | Ya decidido                                                          |
| 9   | Ver archivo                  | Muestra el nombre real y la carpeta                                                                                                              | Sirve para entender un libro mal reconocido                          |
| 10  | Volver a enlazar             | Solo si falta el archivo: abre el selector de archivos de Android                                                                                | Ya decidido                                                          |
| 11  | Selector de archivo (V09)    | Cada archivo con idioma, formato y su propio progreso; el español marcado por defecto. Solo la primera vez                                       | Decisión 11                                                          |
| 12  | Archivo no encontrado (V10)  | Dice qué archivo falta y dónde estaba, que los datos siguen guardados, y ofrece "Volver a enlazar"                                               | Heurística 9                                                         |
| 13  | Ver la serie                 | Abre la ficha. Solo desde el estante                                                                                                             | En la vista de portadas no hay ningún nombre que tocar               |
| 14  | Cambiar portada              | Abre la hoja de portadas (V33)                                                                                                                   | Las acciones de un tomo están en su menú (decisión 9)                |

**Construido el 24-12-2026** ([Diseño del estante](./superpowers/specs/2026-12-24-estante-design.md)):

- El menú del tomo tiene también "Ver archivo", con su nombre y su carpeta, y desde el estante, "Ver la serie".
- Los cambios de estado se pueden deshacer desde el aviso inferior (heurística 3).
- "Identificar libro" cambia solo ese tomo: pasa a la serie correcta con su estado, su progreso y sus marcadores, y también se puede deshacer.
- "Volver a enlazar" llegó el 29-12-2026, con el [respaldo](#respaldo-y-recuperación). Con el mismo archivo, el libro se abre donde iba; con otro, pregunta antes (V37).

**Cambiar portada (V33):** añadida el 24-12-2026 ([Diseño de la búsqueda y las portadas](./superpowers/specs/2026-12-24-busqueda-y-portadas-design.md)).

![Cambiar portada: opciones, aviso, imagen propia, sin conexión e imagen que no se abre](./diagramas/wireframes/09-cambiar-portada.png)

| #   | Elemento              | Qué hace                                                            | Por qué así                                                                            |
| --- | --------------------- | ------------------------------------------------------------------- | -------------------------------------------------------------------------------------- |
| 1   | Cambiar portada       | Fila del menú del tomo; abre la hoja                                | Las acciones de un tomo están en su menú (decisión 9)                                  |
| 2   | Del archivo           | La que trae el EPUB. La actual lleva borde y su nombre en negrita   | Se ven las portadas, no una lista de nombres (heurística 6); no depende solo del color |
| 3   | Del catálogo          | La de la obra identificada, con el aviso de que es de toda la serie | Evita creer que es la del tomo (heurística 5)                                          |
| 4   | Elegir imagen         | Abre el selector de fotos de Android                                | No pide permiso para ver las fotos                                                     |
| 5   | Portada cambiada      | Se pone al tocarla; el aviso ofrece "Deshacer"                      | Heurística 3                                                                           |
| 6   | Tu imagen             | La última elegida; sigue ahí aunque se ponga otra                   | Volver atrás es otro toque, sin botón "Restaurar"                                      |
| 7   | Sin la del catálogo   | Dice por qué falta y qué hacer                                      | Heurística 9                                                                           |
| 8   | Imagen que no se abre | Lo dice y deja la portada como estaba                               | Heurística 9                                                                           |

La última pantalla de la lámina, con "Guardar", es la alternativa descartada: suma un toque y una pantalla.

**Quitar de la biblioteca (V30):** la confirmación dice que los archivos pasan a ignorados, que se borran el progreso, los marcadores y los estados, y que los archivos siguen en la carpeta. Botones "Cancelar" y "Quitar". Construido el 27-12-2026; su lámina está en [Lector](#lector).

## Revisión

![Revisión, grupo, mismo tomo, confirmar reemplazo y libros que no se pueden abrir](./diagramas/wireframes/04-revision.png)

| #   | Elemento                  | Qué hace                                                                                                              | Por qué así                                                                       |
| --- | ------------------------- | --------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------- |
| 1   | Aprobar los listos        | Aprueba solo las propuestas claras; lo que necesita una elección se queda                                             | Heurística 5                                                                      |
| 2   | Grupo por serie           | Archivos de una misma serie juntos, con "Ver tomos" (V12) y "Aprobar"                                                 | Ya propuesto en [Biblioteca y estantes](./biblioteca-y-estantes.md); heurística 7 |
| 3   | Varias coincidencias      | "Elegir" abre Identificar con las opciones ya buscadas                                                                | Ya decidido                                                                       |
| 4   | Espera conexión           | "Aprobar así" o "Identificar"; la consulta llega sola                                                                 | Ya decidido                                                                       |
| 5   | Sugerencia                | Para un libro aprobado sin conexión: "Aceptar" o "Descartar"                                                          | Ya decidido                                                                       |
| 6   | Copia exacta              | Solo "Ignorar copia", sin confirmación                                                                                | No se pierde nada: se recupera desde Archivos ignorados                           |
| 7   | Mismo tomo, otro archivo  | "Agregar" o "Reemplazar"; se resalta el que corresponde al idioma                                                     | Heurística 5: el camino probable se destaca sin imponerse                         |
| 8   | Confirmar reemplazo (V13) | Los dos nombres de archivo, qué pasa con el progreso y los marcadores; "Cancelar" y "Reemplazar"                      | Lo pidió el usuario; el botón dice la acción (Material 3)                         |
| 9   | No se puede abrir         | "Protección DRM" o "Dañado", con "Ignorar archivo"                                                                    | Se detecta al importar, no al intentar leer                                       |
| 10  | Deshacer                  | Aparece unos segundos tras aprobar                                                                                    | Heurística 3: deshacer evita pedir "¿Seguro?" cada vez                            |
| 11  | Grupo en revisión (V12)   | Cada archivo con el tomo asignado y un lápiz para corregirlo. Lo dudoso queda fuera de "Aprobar N"; "Sacar del grupo" | Comprobar antes de aprobar varios a la vez                                        |
| 12  | Revisión vacía            | "Todo revisado" y qué aparecerá aquí                                                                                  | Heurística 1                                                                      |

**Construido el 22-12-2026** (V11, V12, V13, V16 y V19), con estas diferencias:

- Los casos 3, 4 y 5 llegaron el mismo día con los catálogos (ver [Identificar libro](#identificar-libro)). Lo dudoso se marca "por comprobar" y se resuelve con "Identificar" o con el lápiz, que abre "Completar datos" (V16).
- "Sacar del grupo" no está: cambiar el título de un archivo lo saca. En su lugar, "Identificar" corrige el grupo entero y cada archivo conserva su tomo.
- El tomo se corrige con − y +, o escribiéndolo, por los intermedios como el 4.5.
- Tocar un libro dentro del grupo lo abre, para comprobar cuál es (heurística 6). "Ya tienes este tomo" lleva también un lápiz, por si la app se equivocó de tomo (heurística 9).
- "Deshacer" aparece también al ignorar, y el aviso sigue visible al cambiar de pantalla (heurística 3).

## Identificar libro

![Identificar libro: buscar, tomo y portada, y completar a mano](./diagramas/wireframes/05-identificar-libro.png)

| #   | Elemento               | Qué hace                                                                                  | Por qué así                                                                |
| --- | ---------------------- | ----------------------------------------------------------------------------------------- | -------------------------------------------------------------------------- |
| 1   | Nombre del archivo     | Recuerda qué archivo se está identificando                                                | Heurística 6                                                               |
| 2   | Búsqueda               | Viene escrita con lo que la app dedujo; se puede cambiar                                  | Menos escritura con el teclado del celular                                 |
| 3   | Tipo                   | Light novel, manga u otros, para acotar resultados                                        | El error más probable es confundir la novela con el manga de la misma obra |
| 4   | Resultado              | Portada, título romanizado, otro título, formato, año y catálogo                          | Ya decidido                                                                |
| 5   | Completar a mano       | Abre V16                                                                                  | Ya decidido                                                                |
| 6   | Tomo                   | Deducido del nombre del archivo, con botones − y +                                        | Corregir un número con dos toques                                          |
| 7   | Portada                | Elegir entre la del archivo y la del catálogo. Va arriba, junto a la obra                 | Ya decidido                                                                |
| 8   | El tomo ya existe      | Avisa que se unirá como otro archivo, con la opción de reemplazar                         | Decisión 14                                                                |
| 9   | Completar a mano (V16) | Título, tipo, autor opcional y tomo. Si ya existe una serie con ese título, se une a ella | Lo mínimo para ordenar el libro                                            |

Sin conexión, Identificar muestra lo consultado antes y avisa que las búsquedas nuevas esperan internet, como decidió [Arquitectura](./arquitectura.md). Si se identifican varios archivos a la vez, la serie se busca una vez y en V15 se asigna un tomo a cada archivo.

**Construido el 22-12-2026** (V14 y V15), con estos añadidos:

- V15 pide también el **nombre principal**: el romanizado, el otro nombre o el que traía el archivo, con los demás detrás de "Ver más nombres" (heurística 6).
- Las series del estante se identifican igual desde los tres puntos de su ficha, "Identificar serie". Si otra serie ya es esa obra, avisa de que las dos se unirán, y se puede deshacer (heurísticas 3 y 5).
- La revisión, el estante y la ficha muestran dos nombres por serie.
- Si la app ya encontró opciones, V14 las muestra sin buscar otra vez.
- En "Otros" cada resultado lleva el autor, porque muchos libros se llaman igual.
- V15 dice de qué catálogo son los datos y enlaza a la página de la obra.
- "Buscar en el catálogo" en V16 y "Completar a mano" en V14 llevan de una a otra sin apilar pantallas.

## Ajustes

![Ajustes, carpetas y archivos ignorados](./diagramas/wireframes/06-ajustes.png)

| #   | Elemento                   | Qué hace                                                                                                                              | Por qué así                                                     |
| --- | -------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- | --------------------------------------------------------------- |
| 1   | Carpetas                   | Abre V18                                                                                                                              | Ya decidido                                                     |
| 2   | Buscar libros nuevos ahora | Revisa las carpetas al momento                                                                                                        | Ya decidido ("buscar ahora")                                    |
| 3   | Archivos ignorados         | Abre V19, con el número de ignorados                                                                                                  | Decisión 12                                                     |
| 4   | Títulos de los libros      | Original o en español                                                                                                                 | Ya decidido; renombrado por la decisión 22                      |
| 5   | Tema                       | Según el sistema, claro u oscuro. Los dos usan la paleta `tinta`; el fondo del lector se elige aparte, en V23                         | El kit de marca ya tiene ambas versiones                        |
| 6   | Reducir movimiento         | Según el sistema, sí o no                                                                                                             | [Formatos de archivo](./formatos-de-archivo.md) pide respetarlo |
| 7   | Voz del sistema            | Abre los ajustes de voz de Android                                                                                                    | En el MVP la voz es la de Android                               |
| 8   | Versión y licencias (V20)  | Versión, licencia GPL-3.0 y licencias de las librerías                                                                                | Las licencias de código abierto exigen mostrarlas               |
| 9   | Carpeta (V18)              | Nombre, ruta, número de libros y última revisión. Tres puntos: Quitar (V31)                                                           | Ya decidido                                                     |
| 10  | Sin acceso                 | Aviso con "Volver a elegir"                                                                                                           | Ya decidido; heurística 9                                       |
| 11  | Agregar carpeta            | Abre el selector de carpetas de Android                                                                                               | Ya decidido                                                     |
| 12  | Archivo ignorado (V19)     | Nombre, motivo (copia exacta, reemplazado, quitado de la biblioteca o no se puede abrir) y "Recuperar", que lo devuelve a la revisión | Heurística 6: el motivo evita tener que recordarlo              |

**Quitar carpeta (V31):** la confirmación dice que sus libros quedarán como "archivo no encontrado" y conservarán su progreso, como ya decidió [Arquitectura](./arquitectura.md).

### Respaldo y recuperación

Construido el 29-12-2026 ([Diseño del respaldo y la recuperación](./superpowers/specs/2026-12-29-respaldo-y-recuperacion-design.md)).

![Respaldo, recuperación y volver a enlazar](./diagramas/mockups/26-respaldo-y-recuperacion.png)

- **Respaldo (V34):** una maleta con la fecha del último respaldo y lo que lleva, "Respaldar ahora" y "Usar un respaldo".
- **Antes de sumar (V35):** dice qué se agrega y en cuántos tomos cambia el avance, que no se borra nada, y deja elegir si se usan también sus ajustes (heurística 5).
- **No es un respaldo (V36):** dice qué archivo es, cómo se llaman los respaldos y ofrece elegir otro (heurística 9).
- **Primera vez (V02):** "Ya tengo un respaldo", debajo de "Elegir carpeta".
- **Estante recuperado:** los tomos se ven a trazos y un aviso lleva a elegir las carpetas (heurística 6).
- **Revisión (V11):** si el libro nuevo es de un tomo cuyo archivo falta, ofrece "Usar este" y "Es otro libro", en vez de "Agregar" y "Reemplazar".

**Idioma de la app:** no aparece mientras haya un solo idioma (heurística 8). Cuando llegue el segundo, se añade una fila "Idioma de la app" que abre el selector de idioma por app de Android.

## Lector

Construido el 27-12-2026. Los wireframes dicen qué hay en cada pantalla; el aspecto final, con piezas de libro y los colores de cada obra, está en los [Mockups](./diagramas/mockups/README.md), y las reglas completas, en el [Diseño del lector completo](./superpowers/specs/2026-12-27-lector-completo-design.md).

![Lector, apariencia, cascada y marcadores](./diagramas/wireframes/07-lector.png)

| #   | Elemento                        | Qué hace                                                                                                                                       | Por qué así                                                                                             |
| --- | ------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------- |
| 1   | Atrás                           | Vuelve; la posición se guarda sola                                                                                                             | Ya decidido                                                                                             |
| 2   | Marcador                        | Marca o desmarca la página actual. La cinta se ve también sin controles y sigue en su texto si cambia la letra                                 | Un toque, como Play Books y Kindle                                                                      |
| 3   | Tres puntos                     | Cambiar archivo (si hay varios) e Identificar libro                                                                                            | Decisión 11                                                                                             |
| 4   | Progreso                        | Capítulo y porcentaje. La barra se divide en las partes del libro, cada una con el ancho de lo que ocupa. Al arrastrar dice adónde se saltaría | Porcentaje y no páginas: las páginas cambian con el tamaño de letra. Las porciones las pidió el usuario |
| 5   | Índice (V22)                    | Capítulos y marcadores en dos pestañas; marca dónde se está                                                                                    | Ya decidido                                                                                             |
| 6   | Apariencia (V23)                | Abre la hoja sobre la página, que cambia en vivo. Vale para todos los libros                                                                   | Heurística 1                                                                                            |
| 7   | Escuchar                        | Empieza la voz en la primera frase de la página visible (V26)                                                                                  | Empezar donde se mira es lo esperado                                                                    |
| 8   | Volver                          | Sale tras cualquier salto. Se va con su aspa, al usarlo o tras pasar 5 páginas                                                                 | Deshacer molesta menos que confirmar cada vez (heurística 3)                                            |
| 9   | Restablecer texto               | Devuelve letra, tamaño, interlineado y márgenes. Solo si se cambió algo                                                                        | Salida sencilla tras probar (heurística 3)                                                              |
| 10  | Letra                           | Original, Serif, Sans y Legible, cada una escrita con su letra                                                                                 | Se elige viéndola                                                                                       |
| 11  | Tamaño, interlineado y márgenes | Una regla con ficha para cada uno. Al arrastrar, la hoja se aparta y la página señala lo que cambia; el párrafo que se leía no se mueve        | Se ve qué hace cada una sin probar a ciegas (heurística 1). Lo pidió el usuario                         |
| 12  | Fondo                           | Claro, Oscuro, Tinta y Tomo, que toma el color de la portada. No depende del tema de la app                                                    | Ya decidido; Tomo lo pidió el usuario                                                                   |
| 13  | Páginas                         | Paginado, hacia el lado, o cascada, hacia abajo. Al elegir uno, la página hace su gesto una vez                                                | Dos nombres que no todos conocen se entienden viéndolos                                                 |
| 14  | Final de una parte, en cascada  | Deslizar una vez más abre la siguiente, sin ningún botón. Deslizar de lado no hace nada                                                        | Se lee de corrido, y no se cambia de capítulo sin querer                                                |
| 15  | Un marcador                     | Capítulo, porcentaje e inicio de la frase. Tocarlo salta a él                                                                                  | Se reconoce sin abrirlo (heurística 6)                                                                  |
| 16  | Borrar marcador                 | Lo borra sin preguntar                                                                                                                         | Se puede deshacer                                                                                       |
| 17  | Aviso                           | "Marcador borrado", con "Deshacer"                                                                                                             | Heurística 3                                                                                            |

- **Toques en la página:** en el centro, muestra u oculta los controles; en los bordes, pasa página. También se desliza.
- **Notas:** tocar el número de una nota la abre en un panel, sin salir de la página. Los demás enlaces saltan sin preguntar.
- Sin controles, el texto ocupa toda la pantalla. Con "reducir movimiento", pasar página no tiene animación.

**Ilustraciones (V24):**

![Visor de ilustraciones: vertical, horizontal, con zoom y dañada](./diagramas/wireframes/10-ilustraciones.png)

| #   | Elemento                 | Qué hace                                                                                     | Por qué así                                        |
| --- | ------------------------ | -------------------------------------------------------------------------------------------- | -------------------------------------------------- |
| 1   | Ilustración en la página | Tocarla la abre, también en el borde                                                         | Quien toca un dibujo quiere verlo, no pasar página |
| 2   | Cerrar                   | Vuelve a la página de la que se partió                                                       | No se pierde el sitio                              |
| 3   | Posición                 | "5 de 38". Deslizar lleva a la siguiente del libro                                           | Heurística 1                                       |
| 4   | Girar                    | Las horizontales salen giradas, a toda la pantalla; el botón las endereza                    | Lo pidió el usuario                                |
| 5   | Miniatura                | Solo con zoom (dos dedos o doble toque). El recuadro marca lo que se ve y lleva a otra parte | Lo pidió el usuario                                |
| 6   | Ilustración dañada       | Lo dice en su lugar; se puede seguir a las demás                                             | Heurística 9                                       |

El fondo es un tono muy oscuro de cada ilustración. Los colores de la imagen no se tocan.

**Fin del tomo (V25) y quitar de la biblioteca (V30):**

![Fin del tomo, menús de tres puntos y quitar de la biblioteca](./diagramas/wireframes/11-fin-y-quitar.png)

| #   | Elemento                | Qué hace                                                        | Por qué así                                      |
| --- | ----------------------- | --------------------------------------------------------------- | ------------------------------------------------ |
| 1   | Fin del tomo            | Sale al avanzar desde la última página. La flecha vuelve a ella | Es el momento de "quiero saber qué pasa"         |
| 2   | Empezar tomo N          | Abre el siguiente; si tiene varios archivos, pregunta cuál      | Es el objetivo del estante                       |
| 3   | Aún no tienes el tomo N | El hueco del que falta, aunque se tenga uno posterior           | No salta un tomo sin avisar                      |
| 4   | Marcar como terminado   | Solo si se llegó al final sin leerlo                            | El estado no cambia solo por ojear (decisión 23) |
| 5   | Cambiar archivo         | Abre el selector (V09). Solo si el tomo tiene varios            | Decisión 11                                      |
| 6   | Quitar de la biblioteca | En los tres puntos de la ficha, la última y separada            | No tocarla sin querer (heurística 5)             |
| 7   | Confirmación            | Dice qué se borra, de cuántos tomos y dónde quedan los archivos | No se puede deshacer                             |
| 8   | Aviso                   | Vuelve al estante. Si la voz leía esa serie, se detiene         | Heurística 1                                     |

Un archivo que no está en la biblioteca no tiene fin del tomo. Si la voz llega al final, se detiene y la pantalla no se abre sola.

## Voz

![Controles de voz, voz no disponible, notificación y pantalla de bloqueo](./diagramas/wireframes/08-voz.png)

| #   | Elemento                  | Qué hace                                                                                                                              | Por qué así                                                  |
| --- | ------------------------- | ------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------ |
| 1   | Leer desde aquí           | Aparece al hojear con la voz sonando; lleva la voz a la página visible                                                                | Ya decidido en [Arquitectura](./arquitectura.md)             |
| 2   | Ir a la voz               | Regresa a la frase que se lee. Mientras hay voz, ocupa el lugar de "Volver a donde estabas"                                           | Lo contrario del 1: si solo se hojeaba, se vuelve sin buscar |
| 3   | Pausa y continuar         | Pausa o sigue la lectura                                                                                                              | Ya decidido                                                  |
| 4   | Velocidad                 | Cada toque pasa a la siguiente: 0,75×, 1×, 1,25×, 1,5× y 2×. Se recuerda                                                              | Un solo botón que muestra el valor actual (heurística 1)     |
| 5   | Detener                   | Apaga la voz y cierra la barra                                                                                                        | Ya decidido                                                  |
| 6   | Barra de voz              | Se queda visible aunque se oculten los demás controles                                                                                | Se puede pausar sin tocar el centro                          |
| 7   | Voz no disponible (V27)   | Dice qué idioma falta y ofrece "Instalar voz", que abre Android                                                                       | Heurística 9                                                 |
| 8   | Notificación (V29)        | Portada, "Tomo N · Capítulo N", nombre de la serie; frase anterior, pausa, frase siguiente; velocidad y detener en la vista expandida | Guía de controles multimedia de Android                      |
| 9   | Pantalla de bloqueo (V29) | Los mismos datos y los tres botones principales. Tocar la tarjeta pide desbloquear y abre el lector                                   | Android decide el diseño; la app elige el contenido          |

La notificación no muestra barra de progreso: la voz no tiene una duración fija como una canción. Atrás y adelante saltan de frase, no de capítulo; saltar de capítulo quedó para después del MVP en [Voces](./voces.md).

## Cargas y estados vacíos

| Situación                                        | Qué se muestra                                                                                         |
| ------------------------------------------------ | ------------------------------------------------------------------------------------------------------ |
| Espera de menos de 1 s                           | Nada, para que no parpadee                                                                             |
| Espera de pantalla completa de 1 a 10 s          | Logo animado, con el color de la obra si se abre un libro; si aparece, se queda al menos medio segundo |
| Espera medible (revisar carpetas)                | Repisa que se llena de libros, logo y contador ("40 de 124 libros")                                    |
| Carga dentro de una lista (resultados, portadas) | Una faja que recorre el hueco de lo que va a llegar, nunca el logo ni un círculo que gira              |
| "Reducir movimiento" activo                      | Logo y faja quietos, con el mismo texto                                                                |
| Sin carpetas                                     | V02                                                                                                    |
| Carpeta sin EPUB                                 | V04                                                                                                    |
| Sin series en curso                              | "Continúa leyendo" no se muestra                                                                       |
| Revisión vacía                                   | "Todo revisado"                                                                                        |
| Búsqueda sin resultados                          | "No hay nada con 'xyz' en tu biblioteca"                                                               |

Las esperas siguen los límites de tiempo de respuesta de Nielsen: a partir de 1 segundo se nota la espera y a partir de 10 hace falta saber cuánto falta.

## Reglas de construcción

- **Textos en recursos:** ningún texto escrito directamente en el código de las pantallas. Todos van en `strings.xml`, con plurales (`plurals`) y números con el formato del idioma ("60 %" en español, "60%" en inglés). Así, añadir un idioma es traducir un archivo.
- **Idiomas por app:** activar la generación automática de la lista de idiomas de Android (`generateLocaleConfig`) cuando haya un segundo idioma.
- **Tamaño de lo tocable:** todo lo que se toca mide al menos 48 dp, como pide Material 3. Las portadas del estante y el botón "+N" tienen el mismo tamaño.
- **Reducir movimiento:** sin animaciones de paso de página, de transición ni del logo cuando está activo.
- **Controles propios:** los botones, campos, menús, diálogos y avisos son los del módulo `design`. Una prueba falla si una pantalla usa los de Material sin adaptar.
- **Listas que se deslizan:** sin animaciones, desenfoques ni sombras difuminadas, para que el estante no pierda fluidez.
- **Indicador de carga:** retraso de 1 segundo antes de mostrarlo y medio segundo mínimo una vez visible.
- **Confirmaciones:** solo para lo que borra datos o reemplaza archivos (decisiones 14 y 16, quitar carpeta). Lo demás se deshace con "Deshacer".
- **Botones de los diálogos:** dicen la acción ("Reemplazar", "Quitar"), nunca "Aceptar".

## Cambios a documentos aprobados

| Documento                                                  | Qué cambia                                                                                                                                                                                                                                                                                                    |
| ---------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| [Biblioteca y estantes](./biblioteca-y-estantes.md)        | La barra inferior con Inicio, Libros, Manga y Más se reemplaza por una pantalla principal con pestañas para el manga (decisiones 1 a 3). La revisión deja de estar en "Más". Un tomo pasa a "Leyendo" tras 2 minutos de lectura activa (decisión 7)                                                           |
| [Arquitectura](./arquitectura.md)                          | Las pantallas de `app` pasan a ser pantalla principal, ficha de serie, revisión, búsqueda y ajustes. El selector de archivo pregunta solo la primera vez (decisión 11). Nuevos "Ignorar archivo" y "Quitar de la biblioteca"                                                                                  |
| [coleccion.dbml](./diagramas/base-de-datos/coleccion.dbml) | `book_file` guarda si el archivo está ignorado y por qué; `review_item` admite los casos "no se puede abrir" e "ignorado"; `reading_progress` acumula el tiempo de lectura activa. El último archivo leído ya existía (`volume.last_read_file_id`). La nota de `book_file` ya no limita a un archivo por tomo |
| Esqueleto en `apps/android/`                               | Quitar la barra inferior y las pantallas Inicio, Libros y Más. Se hace en una tarea aparte, no en esta rama                                                                                                                                                                                                   |

## Alcance del MVP

Entran en el MVP todas las vistas del [inventario](#inventario-de-vistas).

Llega después, sin descartarse:

| Pieza                                          | Cuándo                               | Razón                                                              |
| ---------------------------------------------- | ------------------------------------ | ------------------------------------------------------------------ |
| Pestañas Todo, Libros y Manga                  | Versión 2, con el manga              | Antes solo hay libros                                              |
| Barra inferior                                 | Cuando haya 3 destinos de igual peso | Material 3 la recomienda a partir de 3                             |
| Selector "Idioma de la app"                    | Con el segundo idioma                | Un menú con una sola opción solo estorba                           |
| Colecciones propias en la pantalla principal   | Después del MVP                      | Ya decidido en [Biblioteca y estantes](./biblioteca-y-estantes.md) |
| Saltar de capítulo y temporizador en la voz    | Después del MVP                      | Ya decidido en [Voces](./voces.md)                                 |
| Diseño para tablet u horizontal (riel lateral) | Sin fecha                            | Fuera del MVP de [Formatos de archivo](./formatos-de-archivo.md)   |
| Aviso de libros nuevos tras la revisión diaria | Sin fecha                            | Exigiría el permiso de notificaciones                              |

## Pendientes y datos sin verificar

- Los 2 minutos de lectura activa son un valor inicial: falta probarlos con los EPUB del usuario.
- Falta comprobar cómo detecta Readium un EPUB con DRM o dañado al importar, para el caso "no se puede abrir".
- Falta medir cuántas portadas de 48 dp o más caben en el ancho del celular del usuario; 4 es la estimación.
- Reconocer obras literarias y sus sagas: hoy un libro como "Harry Potter 2" se toma por novela ligera, porque trae número de tomo, y se abre hacia el lado contrario hasta corregir su tipo.
- Sigue pendiente, heredado de [Biblioteca y estantes](./biblioteca-y-estantes.md), qué título en español se usa cuando solo existe el de fans.

Fuentes consultadas el 21-12-2026:

- [Android: diseños y patrones de navegación](https://developer.android.com/design/ui/mobile/guides/layout-and-content/layout-and-nav-patterns)
- [Compose: barra de navegación](https://developer.android.com/develop/ui/compose/components/navigation-bar)
- [Material 3: pestañas](https://m3.material.io/components/tabs/guidelines)
- [Nielsen Norman Group: navegación escondida en celular](https://www.nngroup.com/articles/find-navigation-mobile-even-hamburger/)
- [Nielsen Norman Group: 10 heurísticas de usabilidad](https://www.nngroup.com/articles/ten-usability-heuristics/)
- [Nielsen Norman Group: escalas de tiempo en UX](https://www.nngroup.com/articles/powers-of-10-time-scales-in-ux/)
- [Nielsen Norman Group: bienvenida en apps móviles](https://www.nngroup.com/articles/mobile-app-onboarding/)
- [Android: controles multimedia](https://developer.android.com/media/implement/surfaces/mobile)
- [Android: idiomas por app](https://developer.android.com/guide/topics/resources/app-languages)
