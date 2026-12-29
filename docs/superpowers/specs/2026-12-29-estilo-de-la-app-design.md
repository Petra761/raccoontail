# Diseño del estilo de la app

Fecha de redacción: 29-12-2026

Diseño de la sesión 9b (issue 15): llevar el estilo del lector al resto de la app. Estado: aspecto y animaciones aprobados por el usuario el 29-12-2026, con sus [mockups](../../diagramas/mockups/README.md) (láminas 7 a 25); lo marcado como "decisión de Claude" se concretó al escribirlo.

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [De dónde sale el color](#de-dónde-sale-el-color)
- [Piezas nuevas](#piezas-nuevas)
- [Pantallas](#pantallas)
- [Abrir un libro](#abrir-un-libro)
- [Pasar de una pantalla a otra](#pasar-de-una-pantalla-a-otra)
- [Cargas y errores](#cargas-y-errores)
- [Datos](#datos)
- [Accesibilidad](#accesibilidad)
- [Fluidez](#fluidez)
- [Fuera de alcance](#fuera-de-alcance)
- [Pendiente de comprobar](#pendiente-de-comprobar)

## Objetivo

- Que toda la app parezca hecha del mismo libro que el lector, para que pasar de una pantalla a otra no desentone.
- Que las animaciones expliquen lo que pasa: de dónde sale un libro, adónde va y qué se puede deshacer.

Solo cambia cómo se ve cada pantalla y cómo se pasa de una a otra. Lo que hace cada una y cómo se llega a ella sigue igual, según [Interfaz y navegación](../../interfaz-y-navegacion.md).

Sería un fracaso que el estante se deslice peor que antes, que una animación retrase la lectura o que un dibujo oculte lo que se puede tocar.

## Enfoques

Todos los elegidos los eligió el usuario viendo los mockups.

| Parte              | Descartado                                                             | Elegido                                               |
| ------------------ | ---------------------------------------------------------------------- | ----------------------------------------------------- |
| Búsqueda           | El estante que contesta: resultados sobre una sola repisa              | Un escaparate por obra, con el color de su portada    |
| Revisión           | Tarjetas con forma de caja plana: no parecían cajas, y menos en oscuro | Cajas de cartón en perspectiva, con los botones fuera |
| Entrar a la ficha  | La repisa del estante que se agranda                                   | El tomo se adelanta y el fondo toma su color          |
| Mini reproductor   | El libro de pie en su repisa                                           | El libro tumbado, visto por el lomo                   |
| Espera de un libro | El logo quieto y azul: desentona con el color de la obra               | El logo animado con el color de la obra               |

## De dónde sale el color

| Pantalla                                     | Colores                                                       |
| -------------------------------------------- | ------------------------------------------------------------- |
| Principal, estante y sus hojas               | De la app. Cada tarjeta de "Continúa leyendo", los de su tomo |
| Ficha de serie                               | Del tomo por el que se va                                     |
| Menú del tomo, portada y sus diálogos        | Del tomo que se tocó                                          |
| Búsqueda                                     | De la app. Cada escaparate, los de su portada                 |
| Revisión, buscar en el catálogo              | De la app                                                     |
| Datos de la obra elegida y "Completar datos" | De la portada elegida                                         |
| Ajustes, carpetas, ignorados y primera vez   | De la app                                                     |
| Mini reproductor                             | Del libro que se escucha, en cualquier pantalla               |
| Espera al abrir un libro                     | Del libro que se abre                                         |

Una portada que no da color usa los tonos de la app, como en el lector.

El cartón, la madera, el latón y la cartulina tienen colores fijos, con su versión para oscuro: siguen siendo del mismo material, más apagados. Las etiquetas de papel son claras también en oscuro, con la tinta oscura.

## Piezas nuevas

Van en `design`, junto a las del lector. Lo que ya existe (faja, cinta, solapa, ficha de opción, banda, diálogo y menú de papel) se usa tal cual.

| Pieza               | Dónde se usa                                                                      |
| ------------------- | --------------------------------------------------------------------------------- |
| Barra de libro      | Arriba en todas las pantallas. Al deslizar aparece su doble filete                |
| Faja de aviso       | Libros nuevos (filetes ocres, pila de libros) y carpeta sin acceso (roja)         |
| Campo de papel      | Búsqueda, título, autor y tomo                                                    |
| Interruptor         | "Lomos en los leídos" y "Solo favoritos": un libro que pasa de abierto a cerrado  |
| Papelito            | Filtros puestos, con su equis                                                     |
| Escaparate          | "Continúa leyendo", resultados de la búsqueda y del catálogo                      |
| Repisa ancha        | Ficha, diálogos, errores, primera vez y mini reproductor                          |
| Hueco a trazos      | Lo que falta: tomo sin archivo, sin resultados, estante vacío, carpeta por elegir |
| Caja de cartón      | Revisión y "Todo revisado"                                                        |
| Cajón y carpeta     | Ajustes y Carpetas                                                                |
| Repisa que se llena | Progreso de la primera revisión y de "Leyendo libros nuevos"                      |

- **Iconos:** los de Material se cambian por otros de trazo grueso, como los del lector. Cada uno lleva su nombre al lado, salvo los muy conocidos (atrás, buscar, ajustes, cerrar, más opciones, corazón).
- **Logo animado:** pasa de `app` a `design` y admite los colores de la obra. Es el logo, no un adorno: solo aparece en las esperas.

## Pantallas

Las medidas y los dibujos exactos salen de los mockups.

| Pantalla            | Láminas | Lo que cambia                                                                                                                                     |
| ------------------- | ------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Principal y estante | 7 y 8   | Aviso como faja, dos solapas junto a "Tu estante", cuadrículas sobre repisa, filtros como papelitos, hojas con dibujos                            |
| Ficha y tomo        | 9 y 10  | Repisa de lado a lado con el número grande detrás, tomos como índice impreso, cinta en el que se lee, tres estados dibujados, portadas en fichas  |
| Búsqueda            | 13 y 14 | La lupa se despliega como faja; un escaparate por obra; las recientes son libros tumbados                                                         |
| Revisión            | 15 y 16 | Una caja por propuesta. Los libros saltan al aprobarse y vuelven con "Deshacer"; "Ver tomos" los reparte en repisas                               |
| Identificar         | 17 a 19 | El libro en su repisa y las obras en escaparates; la portada elegida da color; los nombres son fajas; el tipo enseña hacia dónde se abre el libro |
| Ajustes             | 20 y 21 | Un mueble con dos cajones; carpetas de cartulina; los ignorados en una repisa, con su motivo dibujado                                             |
| Mini reproductor    | 22      | El libro tumbado, con la pausa en su faja y una etiqueta que recorre el resaltador mientras suena                                                 |
| Primera vez         | 23 a 25 | Una carpeta a trazos; al elegirla, sus libros llenan la repisa, que es la barra de progreso, y acaban en el aviso de libros nuevos                |

- "La portada" se elige arriba, junto a la obra, y no al final de la pantalla. Es lo único que cambia de sitio.
- El mini reproductor ocupa unos 20 dp más que hoy.
- La hoja "¿Qué archivo quieres leer?", el fin del tomo y "Quitar de la biblioteca" ya tienen el estilo desde la sesión 9.

## Abrir un libro

Láminas 11 y 12. La portada que se tocó sale de su sitio, crece hasta llenar la pantalla y se abre sobre la página del lector.

| Momento                   | Duración           | Qué se ve                                                                           |
| ------------------------- | ------------------ | ----------------------------------------------------------------------------------- |
| Seguir                    | 0,6 s más la carga | La portada crece, espera a la página y se abre                                      |
| Empezar                   | 1 s más la carga   | Antes de abrirse, se le quita la faja                                               |
| Desde el mini reproductor | 0,82 s             | El libro tumbado gira, se pone de pie y se abre                                     |
| Volver                    | 0,42 s             | El libro se cierra y vuelve a su sitio. Al mini reproductor, 0,62 s si la voz sigue |

- **Hacia dónde se abre** depende del origen de la obra y no del idioma: las novelas ligeras y el manga llevan el lomo a la derecha; los demás, a la izquierda.
- **El libro se carga mientras tanto.** La tapa espera, cerrada, a que la página esté lista; si la carga pasa de 1 segundo, aparece el logo animado con el color de la obra, medio segundo como mínimo.
- **Si no se sabe de dónde sale la portada,** como al abrir desde otra app o desde el fin del tomo, el libro aparece desde el centro. Si al volver su portada ya no está a la vista, se cierra y se desvanece.
- Tocar "atrás" durante la animación la corta y vuelve.

**Cómo se hace (decisión de Claude):**

| Enfoque                                                  | A cambio de                                                                   | Resultado   |
| -------------------------------------------------------- | ----------------------------------------------------------------------------- | ----------- |
| A. Elementos compartidos de Compose                      | Unen dos dibujos iguales, pero no abren una tapa ni esperan a que cargue algo | Descartado  |
| B. Una capa encima de todo que dibuja el libro que vuela | Hay que decirle de dónde sale cada portada                                    | **Elegido** |

La capa tapa al lector mientras prepara su página: así no se ve en blanco ni saltando de página.

**La tapa espera a la página.** Medido en el celular el 29-12-2026: si se abre mientras el lector carga, la animación se congela entre 75 y 234 ms. Con el libro cerrado y quieto durante la carga, el peor cuadro es de 25 ms. Los números están en la tarea 1 del [plan](../plans/2026-12-29-estilo-de-la-app.md#tarea-1-medida-de-partida-y-prueba-del-libro-que-se-abre).

## Pasar de una pantalla a otra

| Paso                             | Duración      | Qué se ve                                                                             |
| -------------------------------- | ------------- | ------------------------------------------------------------------------------------- |
| Del estante a la ficha, y volver | 0,56 y 0,36 s | El tomo se adelanta, el fondo se tiñe desde él y los demás lomos se colocan a su lado |
| A la búsqueda                    | 0,3 s         | La lupa se despliega como una faja                                                    |
| De la revisión a identificar     | 0,38 y 0,3 s  | Los libros van de la caja a la pantalla, y vuelven                                    |
| A Carpetas y a ignorados         | 0,4 y 0,32 s  | Lo que asoma del cajón sale y crece                                                   |
| Las demás                        | 0,28 s        | La pantalla entra como una hoja desde la derecha                                      |

El gesto de volver de Android funciona en todas: la pantalla sigue al dedo como la hoja, sin el vuelo.

## Cargas y errores

- Valen las reglas de [Interfaz y navegación](../../interfaz-y-navegacion.md#cargas-y-estados-vacíos): nada durante el primer segundo, y medio segundo como mínimo si algo aparece.
- **Dentro de una pantalla** no gira ningún círculo: una faja recorre el hueco de lo que va a llegar (portada del catálogo, ilustración, escaparates de la búsqueda).
- **Un libro que no abre** se ve en una repisa: hueco a trazos si el archivo no está, roto si está dañado, con faja roja y candado si está protegido.
- **Avisos:** la banda oscura en todas las pantallas, encima del mini reproductor y sin taparlo.

## Datos

Sin cambios en la base de datos.

- El mini reproductor necesita, además del título y el tomo, la portada, los dos colores y el tipo de obra.
- Los colores de una portada del catálogo se calculan al mostrarla y se recuerdan mientras la pantalla está abierta. No se guardan.

## Accesibilidad

- Todo lo que se toca mide 48 dp o más. El cajón entero se toca, no solo su tirador.
- TalkBack lee lo mismo que hoy: los dibujos no se anuncian y las animaciones no cambian el orden.
- **Letra al 200 %:** los textos crecen y los dibujos no. Las filas de fichas pasan a dos columnas o a una, y donde el botón principal quedaría fuera se quita el dibujo de adorno.
- **"Quitar animaciones":** cada cambio es inmediato. El logo, el resaltador y la faja de espera quedan quietos.
- Contraste de 4,5 en los textos y de 3 en las marcas sin texto.

## Fluidez

- El estante se mide antes y después en el celular del usuario, con la misma biblioteca de prueba y una versión sin depuración. No puede empeorar.
- En las listas que se deslizan no hay animaciones, desenfoques ni sombras difuminadas. El lugar de una portada se averigua al tocarla, no mientras se desliza.
- Las cajas, el mueble y las carpetas se dibujan con trazados que se preparan una vez por tamaño.

## Fuera de alcance

- Cambiar qué hace cada pantalla o cómo se llega a ella.
- La cola del mapache como adorno.
- Animar el paso de página dentro del lector: después del MVP.
- Tema claro u oscuro elegido a mano, idioma de los títulos, voz y versión en Ajustes: aún no existen en la app y no se dibujan.
- Reconocer obras literarias y sus sagas. Hoy un libro como "Harry Potter 2" se toma por novela ligera, porque trae número de tomo, y se abriría al revés hasta corregir su tipo.

## Pendiente de comprobar

- Que el gesto de volver se vea bien sobre el lector.
