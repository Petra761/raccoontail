# Formatos de archivo

Fecha de redacción: 20-12-2026

Documento de decisiones sobre qué formatos de libro digital soportará RaccoonTail, en qué orden y qué significa "soportado" para cada uno. Estado: aprobado por el usuario el 20-12-2026.

## Índice

- [Contexto](#contexto)
- [Decisiones](#decisiones)
- [Orden de soporte por formato](#orden-de-soporte-por-formato)
- [Qué significa soportado](#qué-significa-soportado)
- [Catálogo de funciones del lector](#catálogo-de-funciones-del-lector)
- [Alcance del MVP](#alcance-del-mvp)
- [Efecto de cada formato en la lectura en voz alta](#efecto-de-cada-formato-en-la-lectura-en-voz-alta)
- [Imágenes](#imágenes)
- [Temas que quedan fuera de este documento](#temas-que-quedan-fuera-de-este-documento)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

## Contexto

RaccoonTail es una app personal de lectura de libros digitales, pensada sobre todo para light novels y manga, con lectura en voz alta mediante herramientas gratuitas.

Datos aportados por el usuario sobre su uso real:

- Obtiene sus light novels (por ejemplo, Make Heroine ga Oosugiru!) como EPUB, a veces en español y a veces en inglés.
- Son trabajos comunitarios (traducciones de fans), así que la calidad del archivo varía. El PDF suele ser lo más confiable para él.
- Algunos PDF no tienen texto seleccionable.
- Experiencias previas negativas: ilustraciones que se veían en blanco y negro o mal rellenadas en el celular, zoom difícil y colección desordenada.
- No es experto en formatos, por lo que este documento explica cada uno en lenguaje llano.

## Decisiones

1. El uso principal es leer light novels y manga con comodidad. Leer otros libros es un uso secundario.
2. Los formatos prioritarios son EPUB, PDF y CBZ. El resto va al final.
3. Cada formato ofrece solo las funciones que técnicamente puede dar. Las funciones no disponibles para un formato se omiten o se desactivan, no se simulan.
4. El primer formato que debe funcionar es **EPUB**, porque es el que permite todas las funciones, incluida la voz.
5. La voz básica entra en el MVP, porque es lo que distingue a la app. Las voces orgánicas se afinan en una sesión aparte.
6. El CBZ (manga) se lee por páginas y sin voz. Leer burbujas de manga en voz alta requeriría OCR sobre dibujos y se descarta por ahora (propuesta aceptada por el usuario).
7. Nada de lo propuesto se descarta: el MVP solo define qué llega primero.

## Orden de soporte por formato

```mermaid
flowchart LR
    A[MVP: EPUB con voz básica] --> B[Versión 2: PDF con texto y CBZ]
    B --> C[Versión 3: búsqueda, resaltados, notas, diccionario]
    C --> D[Versión 4: más animaciones y temas, ruby y furigana]
    D --> E[Versión 5: OCR para PDF escaneado, MOBI/AZW3, TXT, HTML, FB2, DOCX]
```

| Formato       | Qué es                                                         | Prioridad       | Uso previsto                                              |
| ------------- | -------------------------------------------------------------- | --------------- | --------------------------------------------------------- |
| EPUB          | Estándar de libros digitales; el texto se adapta a la pantalla | MVP             | Light novels y libros                                     |
| PDF con texto | Páginas de diseño fijo con texto real                          | Versión 2       | Light novels de fans y otros libros                       |
| CBZ           | Archivo zip de imágenes                                        | Versión 2       | Manga                                                     |
| PDF escaneado | PDF hecho de imágenes, sin texto                               | Versión 5 (OCR) | Leerlo como imágenes desde la versión 2; voz solo con OCR |
| MOBI / AZW3   | Formatos de Kindle, más antiguos y cerrados                    | Versión 5       | Libros de Amazon                                          |
| TXT y HTML    | Texto plano y página web                                       | Versión 5       | Web novels y capítulos descargados                        |
| FB2 y DOCX    | Formatos de nicho                                              | Versión 5       | Traducciones sueltas                                      |

## Qué significa soportado

"Soportado" se mide por niveles. Cada formato llega hasta donde puede.

| Nivel           | Qué incluye                                |
| --------------- | ------------------------------------------ |
| 1. Abrir y leer | Ver el libro en pantalla                   |
| 2. Continuar    | Recordar la posición y permitir marcadores |
| 3. Buscar       | Encontrar texto dentro del libro           |
| 4. Escuchar     | Lectura en voz alta                        |

Nivel máximo esperado por formato:

| Formato                | Nivel 1              | Nivel 2              | Nivel 3              | Nivel 4                            |
| ---------------------- | -------------------- | -------------------- | -------------------- | ---------------------------------- |
| EPUB                   | Sí                   | Sí                   | Sí                   | Sí                                 |
| PDF con texto          | Sí                   | Sí                   | Sí                   | Sí, con extracción de texto limpia |
| PDF escaneado          | Sí                   | Sí                   | Solo con OCR         | Solo con OCR                       |
| CBZ                    | Sí                   | Sí                   | No                   | No                                 |
| TXT y HTML             | Sí                   | Sí                   | Sí                   | Sí                                 |
| MOBI / AZW3, FB2, DOCX | Pendiente de evaluar | Pendiente de evaluar | Pendiente de evaluar | Pendiente de evaluar               |

## Catálogo de funciones del lector

Leyenda: **E** EPUB, **P** PDF con texto, **S** PDF escaneado o de imágenes, **C** CBZ.

**Apariencia del texto**

| Función                                                                                                | Formatos   |
| ------------------------------------------------------------------------------------------------------ | ---------- |
| Cambiar tipografía y tamaño de letra                                                                   | E          |
| Interlineado, márgenes y alineación                                                                    | E          |
| Fondo y color: claro, oscuro, sepia y temas de marca (tinta, violeta, sakura); en P, S y C como filtro | E, P, S, C |
| Brillo propio y filtro de luz cálida                                                                   | E, P, S, C |
| Respetar o ignorar el estilo que trae el libro                                                         | E          |

**Pasar páginas**

| Función                                                                   | Formatos   |
| ------------------------------------------------------------------------- | ---------- |
| Paginado (como libro) o cascada (scroll continuo)                         | E, P, C    |
| Animación de transición: deslizar, volteo de página, desvanecer o ninguna | E, P, C    |
| Toque en los bordes, deslizar, teclas de volumen y teclado                | E, P, S, C |
| Modo "reducir movimiento", que apaga las animaciones                      | Todos      |

**Imágenes y manga**

| Función                                                              | Formatos |
| -------------------------------------------------------------------- | -------- |
| Ilustraciones a pantalla completa con zoom cómodo y colores intactos | E        |
| Dirección de lectura: derecha a izquierda o izquierda a derecha      | C, E     |
| Páginas dobles, ajustar al ancho o a la pantalla, recortar márgenes  | P, S, C  |
| Precarga de la página siguiente                                      | C, S     |

**Orientación dentro del libro**

| Función                                             | Formatos |
| --------------------------------------------------- | -------- |
| Índice de capítulos                                 | E, P     |
| Marcadores                                          | E, P, C  |
| Resaltados y notas                                  | E, P     |
| Recordar la posición y el progreso                  | Todos    |
| Búsqueda de texto                                   | E, P     |
| Diccionario o traducción al seleccionar una palabra | E, P     |
| Soporte de furigana/ruby para ediciones en japonés  | E        |

**Voz**

| Función                                           | Formatos        |
| ------------------------------------------------- | --------------- |
| Leer en voz alta con pausa y control de velocidad | E, P            |
| Resaltar la frase leída y seguirla en pantalla    | E, P            |
| Elegir voz y saltar de capítulo                   | E, P            |
| Temporizador para dormir                          | E, P            |
| OCR para dar voz a PDF escaneados                 | S, más adelante |

**Comodidad general**

| Función                                               | Formatos            |
| ----------------------------------------------------- | ------------------- |
| Funcionar sin internet                                | Todos               |
| Pantalla completa y orientación vertical u horizontal | Todos               |
| Respaldo o sincronización de marcadores y progreso    | Todos (tema aparte) |

## Alcance del MVP

El MVP es un lector de EPUB cómodo y con voz básica.

| Área          | Entra en el MVP                                                                                                                                                                   |
| ------------- | --------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Apariencia    | Tipografía y tamaño, interlineado y márgenes, fondo claro, oscuro, un tema de marca (tinta) y, desde el 27-12-2026, otro con el color de cada tomo. Respeta "reducir movimiento". |
| Pasar páginas | Paginado y cascada, con una animación sencilla de deslizar. Toque en los bordes.                                                                                                  |
| Imágenes      | Pantalla completa con zoom y colores intactos.                                                                                                                                    |
| Orientación   | Índice de capítulos, posición recordada y marcadores.                                                                                                                             |
| Voz           | Lectura en voz alta con pausa, velocidad y resaltado de la frase, con una voz gratuita simple.                                                                                    |
| General       | Funciona sin internet.                                                                                                                                                            |

Razón del orden posterior:

- PDF y CBZ llegan en la versión 2: el PDF reutiliza el índice, las posiciones y la voz construidos para el EPUB.
- Búsqueda, notas y diccionario llegan en la versión 3: son útiles, pero no impiden leer ni escuchar.
- OCR y formatos poco usados llegan al final: son lo más caro de construir y lo que menos se usará.

## Efecto de cada formato en la lectura en voz alta

Esta sección recoge criterios generales sobre cada formato. No se probó con archivos reales del usuario (ver pendientes).

| Formato       | Texto limpio y orden de lectura                                                                                   | Imágenes                                 | Ruby y furigana                                         | Riesgo principal                                                        |
| ------------- | ----------------------------------------------------------------------------------------------------------------- | ---------------------------------------- | ------------------------------------------------------- | ----------------------------------------------------------------------- |
| EPUB          | El texto viene separado en capítulos y con orden de lectura definido; es la mejor base para la voz                | Se saltan o se anuncian como ilustración | Se puede ignorar el ruby al leer, o leerlo si se quiere | Archivos de fans mal armados (capítulos sin separar, texto en imágenes) |
| PDF con texto | La extracción puede mezclar columnas, y traer números de página, encabezados y cortes de línea en medio de frases | Se saltan                                | Suele perderse o quedar mezclado con el texto           | Saltos de página que cortan la lectura; requiere limpieza               |
| PDF escaneado | No hay texto; requiere OCR                                                                                        | Es todo imagen                           | Depende del OCR                                         | Sin OCR no hay voz ni búsqueda                                          |
| CBZ           | No hay texto                                                                                                      | Todo son imágenes                        | No aplica                                               | Sin voz por decisión de diseño                                          |
| TXT y HTML    | Texto directo, sin estructura o con la de la página                                                               | Depende del archivo                      | Depende del archivo                                     | Capítulos sin separar en TXT                                            |

Reglas de diseño derivadas:

- La voz se activa solo cuando el formato ofrece texto extraíble. Si no lo ofrece, la app lo indica en lugar de fallar en silencio.
- Antes de leer, se limpia el texto: se quitan números de página y encabezados repetidos y se unen las líneas cortadas.
- El ruby y el furigana solo importan si el usuario abre ediciones en japonés. Hoy lee en español e inglés, por lo que no es prioridad.

## Imágenes

Requisito nacido de una mala experiencia previa del usuario con una light novel en el celular:

- Tocar una ilustración la abre a pantalla completa.
- El zoom debe ser cómodo con gestos habituales.
- **Ilustraciones horizontales** (pedido por el usuario el 21-12-2026): en vertical ocupan una franja pequeña y desperdician el resto de la página. La app detecta que la imagen es más ancha que alta y la muestra girada, ocupando toda la pantalla, aunque el celular tenga bloqueado el giro.
- **Recuadro de ubicación** (pedido por el usuario el 21-12-2026): con zoom aparece una miniatura de la ilustración con un recuadro que marca la parte visible. Permite moverse a otra parte sin quitar el zoom.
- Dato del primer EPUB de fans probado: 18 de sus 38 imágenes son horizontales. Nueve son dibujos de 399 x 300. Decidido el 27-12-2026: las pequeñas también se giran, y un botón las endereza.
- No se alteran los colores. Las imágenes no deben verse en blanco y negro ni mal rellenadas.
- Cuentan como ilustración las imágenes cuyo lado corto mide al menos 200 puntos (decisión de Claude): así los adornos no llenan el visor.
- El fondo del visor es un tono muy oscuro de la propia imagen. Construido el 27-12-2026 ([Diseño del lector completo](./superpowers/specs/2026-12-27-lector-completo-design.md#ilustraciones)).

## Temas que quedan fuera de este documento

Cada uno se trata en una sesión aparte, según la regla de una sesión por tema:

- **Biblioteca y estante:** consultar el título oficial de la obra, su localización al español (por ejemplo, Nanatsu no Taizai como Los siete pecados capitales), el volumen, y renombrar archivos con nombres feos como `m4k3ine001`. Solo se registra que un EPUB trae dentro título, autor y portada, que podrían servir de fuente. Los demás formatos casi no traen esos datos. Queda pendiente confirmar esto.
- **Voces:** motor de voz, voces gratuitas y cuáles suenan más orgánicas.
- **Arquitectura y plataforma:** aún no decididas.
- **Sincronización y respaldo.**

## Pendientes y datos sin verificar

- Falta confirmar con un PDF real de Makeine si el texto es seleccionable. El usuario indicó que a veces no lo es, pero no se comprobó en este caso.
- Falta evaluar con archivos reales qué tan bien armados están los EPUB de fans, para decidir cuánta limpieza necesita el texto antes de leerlo en voz alta.
- Falta decidir el nivel de soporte de MOBI/AZW3, FB2 y DOCX, y si se admiten los protegidos con DRM (no se trató).
- Falta definir la política de web novels y capítulos descargados: formato de entrada y si se agrupan como un libro.
