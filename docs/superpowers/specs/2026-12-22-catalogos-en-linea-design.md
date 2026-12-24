# Diseño de los catálogos en línea

Fecha de redacción: 22-12-2026

Diseño de la sesión 7 (issue 7): completar y corregir los datos de la colección con AniList, MangaUpdates y Open Library. Estado: aprobado por el usuario el 22-12-2026. Lo marcado como "decisión de Claude" se concretó después, al escribirlo. Parte de [Biblioteca y estantes](../../biblioteca-y-estantes.md), [Arquitectura](../../arquitectura.md) e [Interfaz y navegación](../../interfaz-y-navegacion.md).

## Índice

- [Objetivo](#objetivo)
- [Condiciones de los catálogos](#condiciones-de-los-catálogos)
- [Enfoques](#enfoques)
- [Buscar una obra](#buscar-una-obra)
- [Nombres de la serie](#nombres-de-la-serie)
- [Cola de consultas](#cola-de-consultas)
- [Pantallas](#pantallas)
- [Identificar una serie del estante](#identificar-una-serie-del-estante)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

Que cada serie se reconozca por el nombre que el usuario conoce y que "el siguiente tomo" sea fiable, sin renombrar archivos. El usuario no conoce todas sus series por el mismo tipo de nombre: algunas por el romanizado y otras por el inglés, como _Classroom of the Elite_.

Se considera logrado cuando un libro mal reconocido se corrige buscándolo en el catálogo, y cuando sin internet la app sigue funcionando y las consultas salen al volver la conexión.

## Condiciones de los catálogos

Comprobadas el 22-12-2026 en la documentación de cada uno y con consultas reales. Ninguno pide clave.

| Catálogo                                                  | Límite                                                         | Condiciones                                                                                                               |
| --------------------------------------------------------- | -------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------- |
| [AniList](https://docs.anilist.co/guide/terms-of-use)     | 90 por minuto; ahora 30, por un problema temporal              | Gratis sin fines comerciales. Prohíbe acumular datos en masa y usarlo en servicios que compitan con el suyo               |
| [MangaUpdates](https://api.mangaupdates.com/openapi.yaml) | Unas 2 búsquedas por segundo                                   | Pide identificar la app con una forma de contacto, guardar las respuestas y dar crédito, con enlace a la obra si se puede |
| [Open Library](https://openlibrary.org/developers/api)    | 1 por segundo; 3 si la app se identifica también con un correo | Pide guardar las respuestas y no descargar en masa                                                                        |

La app se identifica con su nombre, su versión y la dirección del repositorio público. No envía ningún correo, así que en Open Library vale el límite de 1 por segundo. A los catálogos solo viaja el título que se busca.

## Enfoques

**A qué catálogo preguntar:**

| Enfoque                              | A cambio de                                    | Resultado   |
| ------------------------------------ | ---------------------------------------------- | ----------- |
| A. A los tres por cada libro         | Gasta el límite y repite resultados            | Descartado  |
| B. Uno tras otro, hasta estar seguro | Una obra difícil necesita dos consultas        | **Elegido** |
| C. Solo AniList                      | No encuentra abreviaturas como "COTE 2nd Year" | Descartado  |

**Qué nombre mostrar:**

| Enfoque                                     | A cambio de                                           | Resultado                  |
| ------------------------------------------- | ----------------------------------------------------- | -------------------------- |
| A. Siempre el romanizado                    | Hay series que el usuario no reconoce por él          | Descartado                 |
| B. Un ajuste general                        | No sirve: cada serie se conoce por un tipo de nombre  | Descartado                 |
| C. Los dos a la vista, y elegir en cada una | Un paso más al identificar, con una opción ya marcada | **Elegido** por el usuario |

## Buscar una obra

- Se hace **una consulta por obra**, no por archivo: los tomos de una serie se consultan juntos.
- **Novela ligera y manga:** AniList y, si no hay coincidencia clara, MangaUpdates. **Otros libros:** Open Library.
- Se piden solo obras del mismo tipo. Los doujinshi no aparecen.
- **Coincidencia clara:** el título es igual, sin contar mayúsculas, tildes ni signos, a uno de los nombres de una sola obra. Se propone sin preguntar.
- **Varias opciones:** hasta 5 obras con un parecido de 0,45 o más. El usuario elige.
- **Sin coincidencias:** el libro sigue con los datos del archivo y se puede aprobar igual.

El parecido mide cuántos pares de letras seguidas comparten dos títulos, de 0 a 1. Si todas las palabras buscadas están en el título, vale al menos 0,6. El límite de 0,45 es una decisión de Claude, medida con consultas reales:

| Búsqueda                  | Resultado                                                                                    |
| ------------------------- | -------------------------------------------------------------------------------------------- |
| Too Many Losing Heroines! | Coincidencia clara en AniList                                                                |
| COTE 2nd Year             | Nada en AniList. En MangaUpdates, una sola opción: _Classroom of the Elite: 2nd Year_ (0,46) |
| makeine                   | Una opción en AniList (0,60)                                                                 |
| Youzitsu                  | Sin coincidencias                                                                            |

## Nombres de la serie

- En los resultados, la revisión y la ficha se ven el nombre principal y otro debajo (heurística 6: reconocer en vez de recordar).
- Al identificar se elige el principal entre el romanizado, el inglés, el japonés y el que traía el archivo. Si no se elige, queda el romanizado.
- La serie guarda todos sus nombres. Un tomo nuevo la encuentra por cualquiera de ellos, sin otra consulta.
- La novela y el manga de una obra pueden compartir nombre: un libro nunca se une a una serie de la que se sabe que es otra obra del catálogo.
- Si un archivo o un catálogo trae el título en español, se guarda como un nombre más. El ajuste para mostrarlo queda sin prioridad.

## Cola de consultas

- Un libro nuevo entra como "espera conexión". WorkManager consulta en cuanto hay internet, aunque la app esté cerrada.
- Sin internet no cuenta como fallo. Tras 5 fallos del catálogo se deja de intentar; "Identificar" sigue disponible.
- Los libros que ya estaban en la revisión al actualizar la app también se consultan.
- **Series ya aprobadas sin catálogo:** una sola sugerencia por serie. Nada cambia sin "Aceptar". Si se descarta, no se repite.
- Si el usuario corrige un libro mientras se consulta, manda lo que escribió.
- La portada del catálogo se descarga solo para los libros que no traen una.

## Pantallas

| Pantalla                          | Qué cambia                                                                                                                                                                                        |
| --------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| Revisión (V11)                    | Tarjetas "¿Cuál es?" con "Elegir", "espera conexión" con "Identificar" y "Aprobar así", y sugerencia con "Descartar" y "Aceptar". "Aprobar los listos" no incluye ninguna de ellas (heurística 5) |
| Grupo (V12)                       | "Identificar" para todo el grupo. El lápiz sigue corrigiendo un solo archivo a mano                                                                                                               |
| Identificar: buscar (V14)         | Según el boceto. La búsqueda viene escrita y las opciones ya encontradas, a la vista. Sin conexión busca en lo ya consultado y lo dice (heurística 9)                                             |
| Identificar: tomo y portada (V15) | Según el boceto, más el nombre principal. Con varios archivos, un tomo para cada uno. Crédito con enlace al catálogo                                                                              |
| Completar a mano (V16)            | Se abre desde "¿No aparece?" y desde el lápiz. Lleva "Buscar en el catálogo", para identificar solo ese archivo                                                                                   |
| Ficha de serie (V07)              | El segundo nombre y "Identificar serie" en los tres puntos                                                                                                                                        |

Si el tomo ya está en el estante, V15 lo avisa, y "Agregar" o "Reemplazar" se eligen después en la revisión, como hasta ahora (decisión de Claude: así la elección está en un solo sitio, heurística 4).

## Identificar una serie del estante

- Cambia los nombres, el tipo y la obra del catálogo. Conserva los tomos, el progreso, los estados y los marcadores.
- Los nombres que venían de una identificación anterior se quitan; los de los archivos se quedan.
- Si esa obra ya está en el estante, las dos series se unen. Un tomo repetido queda como un solo tomo con los dos archivos.
- Se puede deshacer, también la unión (heurística 3).

## Fuera de alcance

- Portadas por tomo desde otras fuentes, sin fecha.
- Menú de cada tomo, portada editable, búsqueda y filtros del estante (sesión 8).
- Ajuste para mostrar el título en español, sin prioridad.
