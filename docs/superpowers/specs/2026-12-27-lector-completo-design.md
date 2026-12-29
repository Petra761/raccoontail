# Diseño del lector completo

Fecha de redacción: 27-12-2026

Diseño de la sesión 9 (issue 9): completar el lector hasta el alcance del MVP. Estado: aprobado por el usuario el 27-12-2026, con sus [mockups](../../diagramas/mockups/README.md); lo marcado como "decisión de Claude" se concretó al escribirlo.

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [Estilo: piezas de libro](#estilo-piezas-de-libro)
- [Reacciona a la obra](#reacciona-a-la-obra)
- [Apariencia y paso de página](#apariencia-y-paso-de-página)
- [Ilustraciones](#ilustraciones)
- [Marcadores](#marcadores)
- [Barra de progreso y volver](#barra-de-progreso-y-volver)
- [Elegir archivo](#elegir-archivo)
- [Fin del tomo](#fin-del-tomo)
- [Quitar de la biblioteca](#quitar-de-la-biblioteca)
- [Datos](#datos)
- [Accesibilidad](#accesibilidad)
- [Orden de trabajo](#orden-de-trabajo)
- [Fuera de alcance](#fuera-de-alcance)
- [Pendiente de comprobar](#pendiente-de-comprobar)

## Objetivo

- Leer una light novel de principio a fin sin echar de menos otra app: texto a gusto, ilustraciones completas y a color, y un paso directo al tomo siguiente.
- Que el lector parezca de RaccoonTail y de la obra que se lee, no una pantalla genérica de Android.

Sería un fracaso que el adorno distraiga de la lectura, que un color de portada deje un texto difícil de leer o que algo altere los colores de una ilustración.

## Enfoques

**Aspecto:**

| Enfoque                                   | A cambio de                                            | Resultado                  |
| ----------------------------------------- | ------------------------------------------------------ | -------------------------- |
| A. Material 3 con los colores de la app   | Se ve genérico                                         | Descartado por el usuario  |
| B. La cola del mapache como adorno        | No encaja en estas pantallas                           | Descartado por el usuario  |
| C. Piezas de libro: faja, cinta y solapas | Hay que dibujar los controles en vez de usarlos hechos | **Elegido** por el usuario |

**A qué reacciona el color:**

| Enfoque                                   | A cambio de                                              | Resultado                  |
| ----------------------------------------- | -------------------------------------------------------- | -------------------------- |
| A. Siempre el azul de la app              | Todas las obras se ven igual                             | Descartado por el usuario  |
| B. La portada del tomo y cada ilustración | Hay que corregir los colores que no se leen              | **Elegido** por el usuario |
| C. La escena o el capítulo que se lee     | Distrae, y la app tendría que adivinar el tono del texto | Descartado                 |

**Dónde vive el estilo en el código (decisión de Claude):**

| Enfoque                        | A cambio de                                             | Resultado   |
| ------------------------------ | ------------------------------------------------------- | ----------- |
| A. Dentro de `reader`          | El resto de la app no podría usarlo                     | Descartado  |
| B. Copiado en `reader` y `app` | Dos versiones que se irían separando                    | Descartado  |
| C. Un módulo nuevo, `design`   | Mover allí el tema y las letras, que hoy están en `app` | **Elegido** |

El C es el que permite que las demás pantallas tomen después el mismo estilo sin rehacerlo. `app` y `reader` usan `design`; `design` solo usa `core-domain`.

**Cómo se cambia el texto:** con los ajustes propios de Readium. Escribir estilos por nuestra cuenta daría más control, pero se rompería con cada libro distinto.

## Estilo: piezas de libro

Las medidas y los colores exactos salen de los mockups.

| Pieza            | Dónde se usa                                                                                               |
| ---------------- | ---------------------------------------------------------------------------------------------------------- |
| Faja             | Barra superior, con el número del tomo y la serie. También envuelve la opción elegida y el botón principal |
| Cinta            | Marcador: cae desde arriba y se ve aunque los controles estén ocultos                                      |
| Solapa           | Hojas que suben desde abajo (apariencia, elegir archivo) y pestañas del índice                             |
| Regla            | Tamaño, interlineado y márgenes: una regla con marcas                                                      |
| Índice impreso   | Capítulos unidos a su porcentaje por una línea de puntos                                                   |
| Separador        | "Volver a Capítulo 3" tras un salto                                                                        |
| Repisa con lomos | Fin del tomo y quitar de la biblioteca. Es la del estante                                                  |
| Banda            | Avisos, como "Serie quitada de la biblioteca"                                                              |

- **Letras:** Dela Gothic One en números y encabezados, Zen Kaku Gothic New en títulos y botones. Ya están en la app.
- **Iconos:** de trazo grueso con puntas redondas, dibujados para la app.
- **Sin mapache:** su cola no se usa como adorno en ninguna de estas pantallas. El logo se queda donde ya está.
- **La barra de voz y el panel de notas** toman los mismos colores y letras, sin cambiar lo que hacen (decisión de Claude: van sobre la misma página y desentonarían).

## Reacciona a la obra

| Qué cambia             | De dónde toma el color                                                             |
| ---------------------- | ---------------------------------------------------------------------------------- |
| Controles del lector   | Del tomo. El color principal va en faja, cinta y barra; el segundo, en los filetes |
| Papel de los paneles   | Del color principal, muy suave en claro y muy oscuro en oscuro                     |
| Fondo de página "Tomo" | Del color principal, casi blanco o casi negro. Solo si el usuario lo elige         |
| Visor                  | De cada ilustración, en un tono muy oscuro                                         |
| Fin del tomo           | Del tomo que sigue, si está en la biblioteca; si no, del que se terminó            |

- **Color principal:** el del lomo, que la app ya calcula.
- **Segundo color:** el más presente entre los vivos cuyo tono se aleje al menos 40 grados del principal. Si no hay, se usa una versión más clara del principal.
- **Siempre se lee:** todo texto tiene un contraste de al menos 4,5 con su fondo, y las marcas sin texto, de al menos 3. Si un color no llega, se oscurece o se aclara hasta cumplirlo. El texto sobre la faja va en blanco o en tinta, el que mejor se lea.
- **Portada sin color, o libro que no está en la biblioteca:** los tonos de la app. En ese caso no aparece el fondo "Tomo".
- **Claro u oscuro:** los controles siguen el tema de la app; la página, el fondo que se eligió.
- **Las ilustraciones nunca se tiñen,** ni por el fondo de página ni por el visor.

## Apariencia y paso de página

La hoja de apariencia (V23) se abre sobre la página, que cambia en vivo. Vale para todos los libros.

| Ajuste         | Opciones                                                    |
| -------------- | ----------------------------------------------------------- |
| Letra          | Original (por defecto: la del libro), Serif, Sans y Legible |
| Tamaño         | De 70 % a 200 %                                             |
| Interlineado   | Original (por defecto) o de 1,2 a 2                         |
| Márgenes       | De 50 % a 200 %                                             |
| Fondo          | Claro (por defecto), Oscuro, Tinta y Tomo                   |
| Paso de página | Paginado (por defecto) o Cascada                            |

- Los límites son decisión de Claude y se ajustan al probarlos.
- **Letras (decisión de Claude):** Serif es Noto Serif, Sans es la del sistema y Legible es Atkinson Hyperlegible, pensada para baja visión. Las dos que se incluyen tienen licencia OFL.
- **"Restablecer texto"** aparece si se cambió algo del texto. Devuelve letra, tamaño, interlineado y márgenes; no toca el fondo ni el paso de página.
- **Interlineado:** Readium solo lo cambia si se desactivan los estilos avanzados del libro. Por eso "Original" los deja como están, y elegir un valor puede cambiar también otros detalles del texto.
- **Al cambiar algo se conserva el punto de lectura,** aunque el texto se reparta en otras páginas.

### Cambios a la vista

Aprobado el 29-12-2026, después de usar la hoja en el celular: los cambios eran bruscos y no se notaba qué hacía cada regla. Se ve en el mockup [Apariencia en movimiento](../../diagramas/mockups/06-apariencia-en-movimiento.png).

- **El párrafo que se leía no se mueve** mientras la hoja está abierta: queda arriba de su página o, en cascada, a la altura en que estaba. Al cerrarla el texto se vuelve a repartir y el párrafo puede quedar a otra altura, en la página que se ve.
- **La regla se maneja con una ficha** con punta hacia su marca. Lo recorrido se pinta, y mientras el valor es el del libro la ficha va vacía. Al arrastrar, las marcas cercanas crecen, una faja dice el valor encima del dedo y una silueta recuerda dónde se empezó.
- **La hoja se aparta al arrastrar** y deja solo la regla que se usa. Con un toque, los botones o TalkBack no se aparta.
- **Cada regla enseña en la página lo que mide:** el alto de la letra, los renglones o los márgenes. Las guías siguen un momento después de soltar.
- **Las opciones cambian con una faja que se desliza.** Con la letra, la página se reescribe de arriba abajo; el fondo se extiende desde la muestra tocada; el modo hace una vez su gesto, hacia el lado o hacia abajo.
- **Con "Quitar animaciones" todo eso es instantáneo** y la página no hace el gesto. Las guías siguen saliendo.
- Mientras Readium vuelve a cargar la página o cambia la letra, se ve una foto de la anterior, para que no parpadee.

### Paginado y cascada

**Paginado:** se desliza o se toca un borde. La animación es la de Readium, corta.

**Cascada:** el texto corre hacia abajo. Al llegar al final de una parte del libro, deslizar una vez más lleva al inicio de la siguiente, y al revés, al final de la anterior. Tocar un borde avanza o retrocede casi una pantalla (decisión de Claude). Deslizar de lado no hace nada, para no cambiar de capítulo sin querer (decisión de Claude).

Se comprobó en el celular del usuario el 27-12-2026. Readium no pasa de parte por su cuenta al deslizar hacia arriba, así que lo hace la app, y tampoco dice en cascada qué página se ve: el final se mide con el propio texto.

**"Reducir movimiento":** sin animaciones de página, de cinta ni de hojas.

## Ilustraciones

Tocar una ilustración abre el visor (V24), aunque esté en el borde de la página. No pasa página.

- **Fondo:** un tono muy oscuro de la propia imagen.
- **Giro:** las más anchas que altas se muestran giradas, también las pequeñas. Un botón las endereza.
- **Zoom:** con dos dedos o con doble toque. Aparece una miniatura con un recuadro que marca lo que se ve; tocarla o arrastrar en ella lleva a otra parte sin quitar el zoom.
- **Pasar de una a otra:** se desliza a la siguiente del libro. Con zoom, primero se recorre la imagen y al llegar al borde se pasa. Arriba dice "12 de 38".
- **Al cerrar,** se vuelve a la página de la que se partió, aunque se hayan visto otras.
- **Qué cuenta como ilustración (decisión de Claude):** las imágenes cuyo lado corto mide al menos 200 puntos. Así, los adornos y separadores no llenan el visor.
- **Memoria:** hay ilustraciones de casi 6000 por 8400 puntos. Se abren reducidas a un tamaño que permite ampliarlas sin que se vean borrosas y sin agotar la memoria.
- **Si una no se puede abrir,** se dice en su lugar y se puede seguir a la siguiente.

## Marcadores

- La cinta de la barra superior marca la página, y otro toque la desmarca.
- Una página marcada muestra la cinta también sin controles.
- La marca es del punto del texto, no del número de página: sigue en su sitio si cambia el tamaño de letra.
- El índice (V22) los lista en la pestaña "Marcadores", en el orden del libro, con el capítulo, el porcentaje y el inicio de la frase.
- Tocar uno salta a él, con "Volver". Borrarlo se puede deshacer.
- Sin marcadores, la pestaña explica cómo se pone uno.
- Los marcadores son de cada archivo: la edición en español y la inglesa tienen los suyos.

## Barra de progreso y volver

- **Porciones:** la barra se divide en las partes del índice, y cada una ocupa lo que esa parte ocupa en el libro. La actual es más alta y se va llenando.
- **Partes muy cortas (decisión de Claude):** las seguidas que no llegarían a verse se juntan en una porción. El nombre que se muestra sigue siendo el de cada parte.
- **Sin índice:** una sola porción.
- **Arrastrar** muestra el capítulo y el porcentaje del punto al que se saltaría. El salto se hace al soltar.
- **Volver:** tras cualquier salto aparece el separador "Volver a Capítulo 3". Se va con su aspa, al usarlo o tras pasar 5 páginas, como hasta ahora.

## Elegir archivo

La hoja V09 ya existe; cambia su aspecto a una ficha por archivo, con el idioma, el formato y el avance.

- Aparece la primera vez que se abre un tomo con varios archivos, con el español elegido. Sin español, el primero.
- Después el tomo se abre con el último que se leyó. Se cambia desde los tres puntos del lector o desde el menú del tomo.
- Cada archivo conserva su posición. Cambiar de archivo no lleva a la página equivalente en el otro idioma.

## Fin del tomo

Avanzar desde la última página abre V25.

| Caso                           | Qué dice                                                    | Botón principal          |
| ------------------------------ | ----------------------------------------------------------- | ------------------------ |
| Terminado, y está el que sigue | "Terminaste el tomo 2"                                      | "Empezar tomo 3"         |
| Terminado, sin el que sigue    | "Terminaste el tomo 2" y el hueco "Aún no tienes el tomo 3" | "Volver a la biblioteca" |
| Solo se ojeó                   | "Fin del tomo 2"                                            | El mismo que tocaría     |

- El tomo se marca como terminado con la regla que ya existe: al ver la última página habiendo leído. "Solo se ojeó" es cuando esa regla no lo da por terminado.
- "Empezar tomo 3" abre el libro; si tiene varios archivos, pregunta cuál.
- Si solo se ojeó, el lomo lleva una cinta y hay un enlace "Marcar como terminado".
- La flecha vuelve a la última página.
- Un libro sin número dice "Terminaste" y su título, sin hueco para otro.
- Un archivo que no está en la biblioteca no tiene esta pantalla: la última página es el final (decisión de Claude).
- Si la voz llega al final, se detiene como hasta ahora; la pantalla no se abre sola (decisión de Claude).

## Quitar de la biblioteca

En los tres puntos de la ficha de serie (V30). Pide confirmación, porque no se puede deshacer.

- **Se borra:** la serie, sus tomos, el progreso, los marcadores, los estados y las portadas que eligió el usuario. También de los archivos que ya no se encuentran.
- **Se conserva:** los archivos, en su carpeta. Pasan a "Archivos ignorados" con el motivo "Quitado de la biblioteca".
- **Si la voz lee esa serie,** se detiene antes de borrar.
- **Al recuperar uno,** vuelve a la revisión como nuevo, sin progreso.
- Todo ocurre junto: si algo falla, no se borra nada y se avisa.
- Al terminar vuelve al estante, con el aviso "Serie quitada de la biblioteca".

## Datos

- **Columna nueva `volume.accent_color`:** el segundo color. Puede faltar. La base pasa a la versión 6, y los colores ya guardados se calculan otra vez para completarlo.
- **Marcadores:** la tabla `bookmark` ya existe y no cambia.
- **Quitar:** `REMOVED_FROM_LIBRARY` ya existe como motivo; falta escribir la operación.
- **Apariencia:** en DataStore, como los ajustes del estante. Un valor que ya no exista vale como el de por defecto.

## Accesibilidad

- Todo lo que se toca mide al menos 48 dp, también las partes finas como la barra y las reglas.
- La opción elegida se distingue por la faja y no solo por el color, y TalkBack la anuncia como elegida.
- Las reglas y la barra se manejan con TalkBack como controles deslizantes, y dicen su valor.
- Con la letra del sistema grande, los textos no se cortan: las fichas pasan a dos por fila y las hojas se desplazan.

## Orden de trabajo

Cada parte se prueba en el celular antes de pasar a la siguiente.

1. Prueba de la cascada, desechable: saber si se puede pasar de parte deslizando.
2. Módulo `design`: tema, letras, colores del tomo y piezas.
3. Apariencia, paginado y cascada.
4. Ilustraciones.
5. Marcadores.
6. Barra de progreso y volver.
7. Elegir archivo y fin del tomo.
8. Quitar de la biblioteca.

Si no cabe, se corta tras el punto 6, y lo que falte va en su propio issue.

Se prueba con una copia de la app con otro nombre de paquete, para no tocar la biblioteca real del usuario.

## Fuera de alcance

- **El resto de la app con este estilo:** estante, ficha, búsqueda, revisión, identificar, ajustes y mini reproductor. Lo pidió el usuario el 27-12-2026 y va en la sesión 9b (issue 15), con sus propios mockups. Aquí solo cambian en esas pantallas la opción "Quitar", su confirmación y su aviso.
- Buscar en el libro, notas y diccionario (versión 3).
- Marcas de ilustraciones y marcadores sobre la barra.
- "Volver a enlazar" (issue 10).

## Pendiente de comprobar

- Que las porciones se distingan en un libro con muchas partes, como el primer tomo de Makeine.
- El segundo color, con más portadas. De momento se probó con una real; el contraste se comprobó en el prototipo con unos 290 colores, en claro y en oscuro, y todos cumplen.
- La fluidez y la memoria del visor con las ilustraciones más grandes, en el celular del usuario.
