# Diseño de la importación y el reconocimiento

Fecha de redacción: 22-12-2026

Diseño de la sesión 6 (issue 6): convertir los EPUB encontrados en series y tomos, con revisión del usuario. Estado: aprobado por el usuario el 22-12-2026. Parte de [Biblioteca y estantes](../../biblioteca-y-estantes.md), [Arquitectura](../../arquitectura.md) y [Interfaz y navegación](../../interfaz-y-navegacion.md).

## Índice

- [Objetivo](#objetivo)
- [Cómo vienen los EPUB reales](#cómo-vienen-los-epub-reales)
- [Enfoques](#enfoques)
- [Reconocer obra y tomo](#reconocer-obra-y-tomo)
- [Importar](#importar)
- [Revisar](#revisar)
- [Pantallas](#pantallas)
- [Abrir con](#abrir-con)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

Que "el siguiente tomo" sea siempre el correcto: los archivos quedan agrupados por serie y en orden, y nada entra sin la aprobación del usuario.

## Cómo vienen los EPUB reales

Cinco archivos del usuario, de dos obras y dos grupos de traducción:

| Archivo                                                   | Título interno                                 | Serie interna                  | Tomo interno |
| --------------------------------------------------------- | ---------------------------------------------- | ------------------------------ | ------------ |
| `01 ¡Demasiadas Heroína Perdedoras!.epub`                 | Too Many Losing Heroines! - Volumen 01 [Vlady] | Too Many Losing Heroines! [NL] | 1            |
| `Makiene-V02-Vlady.epub`                                  | Make Heroine ga Oosugiru! - Volumen 02 [Vlady] | Too Many Losing Heroines! [NL] | 2            |
| `Makeine - V05 [Vlady Pasos].epub`                        | Make Heroine ga Oosugiru! - Volumen 05 [Vlady] | Too Many Losing Heroines! [NL] | 5            |
| `[CoA]Youzitsu Vol 15 EpubVersion by CrazyBerzerk.epub`   | COTE 2nd Year [LN] - Vol 04                    | COTE 2nd Year [LN]             | 4            |
| `[CoA]Youzitsu Vol 15.5 EpubVersion by CrazyBerzerk.epub` | COTE 2nd Year [LN] - Vol 04.5                  | COTE 2nd Year [LN]             | 4.5          |

- Los datos internos son completos y coherentes. Los nombres de archivo cambian de forma y de título dentro de la misma serie.
- El nombre puede contar los tomos de otra manera (15 en total, 4 de _2nd Year_). Los dos tomos de Classroom of the Elite estaban, además, en la carpeta "Makeine".
- La serie viene marcada como `set` y no como `series`.
- Los dos tomos de Classroom of the Elite comparten el identificador interno: no sirve para reconocer un libro.

## Enfoques

**Qué hacer cuando el tomo interno y el del nombre no coinciden:**

| Enfoque                                           | A cambio de                                         | Resultado                                               |
| ------------------------------------------------- | --------------------------------------------------- | ------------------------------------------------------- |
| A. Dudar siempre                                  | Marca como dudosos libros bien etiquetados          | Propuesto primero; descartado al ver los EPUB reales    |
| B. Creer a la serie interna si el título la apoya | Un archivo con los dos datos mal no se detecta solo | **Elegido** por Claude; el usuario lo ve en la revisión |

**Cuándo se importa:**

| Enfoque                                   | A cambio de                         | Resultado   |
| ----------------------------------------- | ----------------------------------- | ----------- |
| A. Al terminar cada búsqueda, en su tarea | La búsqueda tarda algo más          | **Elegido** |
| B. Al abrir Revisión                      | Hay que esperar mirando la pantalla | Descartado  |

**Cómo se agrupa:** la serie se calcula al mostrar la lista, comparando títulos, en vez de guardarla en cada archivo. Así, aprobar o corregir un libro reordena los demás sin pasos extra.

## Reconocer obra y tomo

- **Título:** serie interna; si no hay, título interno; si no, nombre del archivo; si no, carpeta.
- **Tomo:** el de la serie interna; si no hay, el del título interno; si no, el del nombre.
- Se quitan las etiquetas entre corchetes o paréntesis (`[NL]`, `[Vlady]`). `m4k3ine001` da "makeine", tomo 1.
- **Queda por comprobar** (no se aprueba en grupo) si dos pistas dan tomos distintos y ninguna otra desempata, si hay serie sin tomo o si el título sale solo del nombre sin tomo o de la carpeta.
- **Tipo:** light novel si algo lo dice o si tiene tomo; si no, "otros".
- Un libro sin serie ni tomo es una serie de un solo tomo sin número.
- Dos títulos son el mismo si coinciden sin mayúsculas, tildes ni signos.
- La serie guarda todos los títulos conocidos de sus archivos. Un libro nuevo que coincida con cualquiera de ellos se une a ella.

## Importar

- Lee título, autor, serie, tomo, idioma y portada. La portada se guarda en la carpeta privada, de 600 x 900 puntos como máximo.
- Un archivo con DRM o dañado entra a la revisión como "No se puede abrir". Uno que no se pudo leer en ese momento se reintenta en la siguiente búsqueda.
- Cada libro se guarda por separado: si se interrumpe, la siguiente búsqueda continúa.
- Si un archivo sin aprobar o ignorado cambia de contenido, se vuelve a importar como nuevo.

## Revisar

| Caso                           | Qué se puede hacer                                                   |
| ------------------------------ | -------------------------------------------------------------------- |
| Propuesta clara                | Aprobar, sola, por serie o con "Aprobar N listos". Se puede deshacer |
| Por comprobar                  | Completar a mano                                                     |
| Tomo que ya está en el estante | Agregar o Reemplazar; se resalta Reemplazar si el idioma coincide    |
| Copia exacta de otro archivo   | Ignorar copia                                                        |
| No se puede abrir              | Ignorar archivo                                                      |

- Dos archivos del mismo tomo en la misma tanda: se aprueba uno, y el otro pasa a "Ya tienes este tomo".
- **Reemplazar** conserva el estado del tomo, lleva el progreso al mismo porcentaje y deja los marcadores en el archivo anterior, que pasa a ignorados.
- Un libro con progreso entra como "Leyendo".
- Lo aprobado queda marcado para que el catálogo pueda sugerir después (`approved_offline`).

## Pantallas

- **Revisión (V11), grupo (V12), confirmar reemplazo (V13) y completar a mano (V16)**, según los wireframes. Tocar un libro lo abre, para comprobar cuál es (heurística 6).
- **Completar a mano** sirve para un archivo o para todo el grupo; en grupo, cada archivo conserva su tomo. Reemplaza por ahora a "Sacar del grupo": cambiar el título de un archivo lo saca.
- **Archivos ignorados (V19):** motivo y "Recuperar" (heurística 3).
- **Provisional hasta la sesión 8:** el estante de la pantalla principal lista las series, y la ficha, sus tomos en orden. Si un tomo tiene varios archivos, se ve cada uno con su idioma.

## Abrir con

Pedido por el usuario el 22-12-2026: la app aparece en las opciones de Android al abrir un `.epub`. Lo abre como "Abrir EPUB": guarda el progreso, pero no lo agrega a la biblioteca. Va en su propia rama.

## Fuera de alcance

Catálogos en línea e Identificar libro (sesión 7), estante, portadas editables y selector de archivo (sesión 8).
