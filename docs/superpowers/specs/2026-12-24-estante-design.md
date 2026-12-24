# Diseño del estante

Fecha de redacción: 24-12-2026

Diseño de la sesión 8 (issue 8): ver qué se está leyendo y qué sigue. Estado: aprobado por el usuario el 24-12-2026. El aspecto y las reglas se revisaron con él en un prototipo navegable; lo marcado como "decisión de Claude" se concretó al escribir este documento. Parte de [Interfaz y navegación](../../interfaz-y-navegacion.md), [Biblioteca y estantes](../../biblioteca-y-estantes.md) y [Arquitectura](../../arquitectura.md).

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [Aspecto: repisa y faja](#aspecto-repisa-y-faja)
- [Lomos](#lomos)
- [Pantalla principal](#pantalla-principal)
- [Ficha y menú del tomo](#ficha-y-menú-del-tomo)
- [Estados de lectura](#estados-de-lectura)
- [Datos nuevos](#datos-nuevos)
- [Reparto del trabajo](#reparto-del-trabajo)
- [Cambios a documentos aprobados](#cambios-a-documentos-aprobados)
- [Fuera de alcance](#fuera-de-alcance)
- [Pendiente de comprobar](#pendiente-de-comprobar)

## Objetivo

Que al abrir la app se vea qué se está leyendo y qué sigue, y que se abra con un toque. Y que el estante parezca un estante de light novels, no una lista genérica de Android: el usuario lo pidió al ver el primer prototipo.

Sería un fracaso que el adorno estorbe: que cueste saber por dónde se va, o que la lista se trabe al deslizar.

## Enfoques

**Aspecto:**

| Enfoque                                   | A cambio de                                        | Resultado                  |
| ----------------------------------------- | -------------------------------------------------- | -------------------------- |
| A. Material 3 estándar con los colores    | No se distingue de otra app                        | Descartado por el usuario  |
| B. La cola del mapache como progreso      | Sale de la marca, pero le gustaron más los libros  | Descartado por el usuario  |
| C. Repisa con lomos, más faja de progreso | Más trabajo de dibujo y un color guardado por tomo | **Elegido** por el usuario |

**De dónde sale el lomo:**

| Enfoque                              | A cambio de                                          | Resultado   |
| ------------------------------------ | ---------------------------------------------------- | ----------- |
| A. Una imagen real del lomo          | Los EPUB casi nunca la traen                         | Descartado  |
| B. Una franja recortada de la tapa   | Corta caras y letras                                 | Descartado  |
| C. Color de la tapa, título y número | No es igual al lomo físico; cada tomo tiene su color | **Elegido** |

**Cuándo se calcula el color (decisión de Claude):** una sola vez, y se guarda con el tomo. Calcularlo cada vez que se dibuja obligaría a leer todas las portadas al deslizar.

## Aspecto: repisa y faja

- **Repisa:** los libros están de pie sobre una tabla. Lo leído se ve de lomo; lo que falta, de portada.
- **Faja:** como la banda de papel de los tomos japoneses. Crema con el porcentaje en el tomo en lectura; azul con "Sigue" en el siguiente. Los demás solo llevan su número.
- **Color de la serie:** el fondo de la tarjeta y de la cabecera de la ficha se tiñe con el color del lomo del tomo actual.
- **Marca:** el logo con nombre reemplaza el título de texto en la barra superior.
- **Letras:** Dela Gothic One para números y encabezados, Zen Kaku Gothic New para títulos de obras. El resto sigue con la letra del sistema. Las dos tienen licencia OFL.
- Las fuentes se incluyen recortadas a las letras latinas: unos 60 KB en vez de 4,8 MB. Un título en japonés se ve con la letra del sistema.
- Funciona en claro y oscuro. No añade animaciones.

## Lomos

1. Se toma el color más presente de la portada, con ventaja para los vivos y sin contar los casi blancos ni los casi negros.
2. Sin ningún color así, el lomo es crema; si la portada es muy oscura, gris oscuro. Sin portada, crema.
3. El texto va en blanco o en tinta, según cuál contraste más. Si no llega a 4,5 a 1, se oscurece el fondo.
4. En las filas solo cabe el número. En las tarjetas y en la ficha va también el título, en vertical.

El color se calcula al aprobar un libro y al cambiar de portada. Para los tomos que ya están en el estante, se calcula en segundo plano al actualizar la app; mientras tanto se ven en crema.

TalkBack no lee los lomos uno por uno: lee la serie, el tomo actual y cuántos hay leídos. El texto del lomo no crece con el tamaño de letra del sistema, porque lo mismo está escrito al lado.

**Se pueden quitar.** Hay quien prefiere ver solo portadas, así que la hoja "Ver el estante" lleva el interruptor **"Lomos en los leídos"**, encendido al principio (heurística 7). La elección se recuerda.

| Lugar                       | Encendido                              | Apagado                                                            |
| --------------------------- | -------------------------------------- | ------------------------------------------------------------------ |
| Fila de serie               | Leídos de lomo, y después las portadas | Portadas desde el tomo actual; si se terminó la serie, las últimas |
| Tarjeta de Continúa leyendo | Lomos anteriores, actual y siguiente   | Actual y siguiente                                                 |
| Cabecera de la ficha        | Tomo actual entre lomos                | Tomo actual y portadas de los que siguen                           |

La tabla de madera, la faja y el color de fondo se quedan igual en los dos casos. El interruptor no afecta a la cuadrícula, a las portadas sin texto ni a la lista, que nunca llevan lomos.

## Pantalla principal

Los botones provisionales "Abrir EPUB" y "Seguir leyendo" desaparecen. Un archivo suelto se abre desde Android con "Abrir con".

| Pieza            | Cómo funciona                                                                                                                                                            |
| ---------------- | ------------------------------------------------------------------------------------------------------------------------------------------------------------------------ |
| Continúa leyendo | Una tarjeta por serie en curso: lomos anteriores, tomo actual de frente con su faja y el siguiente más pequeño. Un toque abre el libro (heurística 1)                    |
| Fila de serie    | Los últimos leídos de lomo, hasta 5, y después las portadas que quepan. "+N" y el nombre abren la ficha. Una serie terminada muestra hasta 10 lomos                      |
| Tocar            | Una portada abre el libro. Los lomos de una fila abren la ficha: uno solo es demasiado estrecho para acertar con el dedo (heurística 5)                                  |
| Mantener pulsado | En una portada, abre el menú del tomo                                                                                                                                    |
| Libros sueltos   | Al final, en cuadrícula. La portada abre el libro y el nombre, su ficha                                                                                                  |
| Vista y orden    | Un solo botón. Vistas: por serie, cuadrícula, portadas sin texto y lista. Orden: última actividad o alfabético. Las dos elecciones se recuerdan (heurística 7)           |
| Filtros          | Favoritos, tipo y estado. "Ver N" dice cuántas series quedan. Los activos se ven como etiquetas. No se recuerdan al cerrar la app, para que no parezca que faltan libros |
| Mini reproductor | Pausa y cierra la voz desde cualquier pantalla menos el lector. Tocarlo abre el libro donde va la voz                                                                    |

- En cuadrícula y en portadas, cada serie ocupa un lugar, con la portada del tomo por el que se va.
- Las portadas sin texto no muestran título ni progreso: se llega a la ficha con "Ver la serie", en el menú.
- **Estado de una serie, para el filtro:** Pendiente si no se empezó ningún tomo, Terminado si se terminaron todos y Leyendo en los demás casos.

## Ficha y menú del tomo

- **Cabecera:** el tomo actual de frente, entre los lomos de los demás. Debajo, nombres, autor, tipo y "N de M terminados".
- **Corazón:** marca la serie o el libro suelto como favorito.
- **"Seguir con el tomo N"** y la lista de tomos con estado, progreso e idiomas.
- **Menú del tomo:** estado, "Marcar terminados hasta aquí", "Elegir archivo" si tiene varios, "Identificar libro", "Ver archivo" y, desde el estante, "Ver la serie".
- Los cambios de estado se pueden deshacer desde el aviso inferior (heurística 3).
- **Selector de archivo:** se abre la primera vez que se lee un tomo con varios archivos, con el español marcado. Estaba en el issue 9; se adelanta porque sin él no se sabe qué abrir al tocar una portada.
- **Archivo no encontrado:** explica qué falta y dónde estaba. "Volver a enlazar" llega con el issue 10.

## Estados de lectura

| Cambio                | Cuándo ocurre solo                                                                                                 |
| --------------------- | ------------------------------------------------------------------------------------------------------------------ |
| Pendiente a Leyendo   | Tras 2 minutos de lectura activa o de voz                                                                          |
| Leyendo a Terminado   | Al llegar a la última página                                                                                       |
| Leyendo a Terminado   | Al leer el tomo siguiente durante 2 minutos, si el anterior pasa del 90 %. El usuario suele cerrar en los créditos |
| Terminado a Pendiente | Nunca solo. A mano, el conteo de los 2 minutos empieza de cero                                                     |

- Saltar a la última página de un tomo pendiente no lo termina: puede ser solo para ver las ilustraciones.
- Tampoco termina uno en lectura mientras se pueda "Volver a donde estabas": se está de paso. Si se sigue leyendo ahí, a las 5 páginas ya cuenta.
- Si el usuario puso un tomo en Leyendo a mano, leer el siguiente no lo termina. Llegar a su última página, sí.
- Deshacer una identificación conserva lo que se leyó o se marcó mientras tanto.
- La lectura activa es la ya decidida: pantalla encendida y un cambio de página en el último minuto, o la voz sonando.

## Datos nuevos

La base de datos pasa a la versión 5, con su migración y su prueba:

| Tabla    | Columna       | Qué guarda                                                     |
| -------- | ------------- | -------------------------------------------------------------- |
| `series` | `is_favorite` | Si es favorita. Al unir dos series, basta con que una lo fuera |
| `volume` | `spine_color` | Color del lomo. Vacío significa que todavía no se ha calculado |

La vista, el orden y el interruptor de los lomos se guardan con los ajustes, no en la base de datos.

Las portadas pasan a cargarse con Coil, que ya está en el proyecto, para no volver a leerlas del disco al deslizar.

## Reparto del trabajo

El aspecto cuesta más que un estante normal. Se propone cortar en dos issues, y que la v0.2.0 salga al terminar el segundo:

1. **Issue 8:** estados de lectura, datos, lomos, pantalla principal con sus vistas, orden, filtros y favoritos, ficha, menú del tomo, selector de archivo, mini reproductor y rendimiento de las listas.
2. **Issue 8b, nuevo:** búsqueda por cualquier título o nombre de archivo, y "Cambiar portada" (la del archivo, la del catálogo o una imagen del celular).

## Cambios a documentos aprobados

| Decisión anterior                                                          | Ahora                                                                                                                                |
| -------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------ |
| La vista de lomos queda para la web: no funciona bien en celular           | Los lomos entran en el celular, pero solo para lo ya leído y para la cabecera. Un estante hecho solo de lomos sigue siendo de la web |
| "Favoritos" es un ejemplo de colección propia, para después del MVP        | Favorito es una marca simple de la serie y entra ahora. Las colecciones propias siguen para después                                  |
| La fila muestra el tomo en lectura y los siguientes, y el que sigue, borde | También muestra los leídos, de lomo. La faja azul reemplaza el borde                                                                 |
| Dos vistas: portadas y lista                                               | Cuatro vistas                                                                                                                        |
| Menú de tres puntos en cada tomo del estante                               | En el estante, solo al mantener pulsado: no caben. En la ficha siguen los tres puntos                                                |
| Un tomo se termina al llegar al final                                      | También al empezar el siguiente, si pasa del 90 %                                                                                    |

## Fuera de alcance

- Colecciones propias, filtro por autor y ajuste para mostrar el título en español.
- "Fin del tomo" y "Quitar de la biblioteca": no están en ningún issue. Se propone sumarlos al 9.
- "Volver a enlazar" (issue 10).
- Llevar este aspecto al lector, los ajustes y la revisión. Usarán las mismas letras en los títulos, sin repisa.

## Pendiente de comprobar

- El color del lomo se probó fuera de la app, con tres imágenes de un EPUB real y tres casos dibujados. Falta verlo en la app, con más portadas.
- La fluidez al deslizar se mide en el celular del usuario, con una versión sin depuración.
- Los 2 minutos y el 90 % son valores iniciales.
