# Diseño del respaldo y la recuperación

Fecha de redacción: 29-12-2026

Diseño de la sesión 10 (issue 10): que el usuario no pierda su colección ni su progreso. Estado: aprobado por el usuario el 29-12-2026. Parte de [Sincronización y respaldo](../../sincronizacion-y-respaldo.md), que ya decidió qué se protege y cómo se combina; aquí se concreta cómo se construye y cómo se ve.

## Índice

- [Pantallas](#pantallas)
- [Archivo de respaldo](#archivo-de-respaldo)
- [Sumar un respaldo](#sumar-un-respaldo)
- [Respaldo automático de Android](#respaldo-automático-de-android)
- [Volver a enlazar](#volver-a-enlazar)
- [Datos y código](#datos-y-código)
- [Enfoques descartados](#enfoques-descartados)
- [Pruebas](#pruebas)
- [Miniaturas de las portadas](#miniaturas-de-las-portadas)
- [Fuera de alcance](#fuera-de-alcance)

## Pantallas

![Respaldo, recuperación y volver a enlazar](../../diagramas/mockups/26-respaldo-y-recuperacion.png)

La pieza nueva es una maleta: es lo que se lleva la biblioteca a otro celular. Sin respaldos, dentro solo hay huecos.

| Vista                  | Qué hace                                                                                                    | Por qué así                                                            |
| ---------------------- | ----------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------- |
| Cajón "Respaldo"       | Tercer cajón de Ajustes, con la fecha del último. Abre la pantalla Respaldo                                 | Mismo gesto que los otros dos cajones (heurística 4)                   |
| Respaldo               | "Respaldar ahora" abre "Guardar como"; "Usar un respaldo", el selector de archivos. Dice qué lleva y qué no | Se ve si hay respaldo y de cuándo (heurística 1)                       |
| Antes de sumar         | Fecha del respaldo, qué cambia, que no se borra nada y si se usan sus ajustes                               | Se confirma sabiendo qué va a pasar (heurística 5)                     |
| No es un respaldo      | Dice qué archivo es, cómo se llaman los respaldos y ofrece elegir otro                                      | Heurística 9                                                           |
| Primera vez            | Añade "Ya tengo un respaldo" debajo de "Elegir carpeta"                                                     | Quien cambia de celular no tiene por qué buscarlo en Ajustes           |
| Recuperado             | El estante completo, con los tomos a trazos, y un aviso que lleva a elegir carpetas                         | El siguiente paso está a la vista (heurística 6)                       |
| Falta el archivo (V10) | Añade "Volver a enlazar", que abre el selector de archivos                                                  | Ya decidido en [Interfaz y navegación](../../interfaz-y-navegacion.md) |
| Se eligió otro archivo | Avisa de que no es el mismo y pregunta si se usa. Dice en qué punto se sigue y qué pasa con los marcadores  | Un error al elegir no cambia el tomo sin avisar (heurística 5)         |
| Revisión               | Un libro nuevo del tomo que falta se presenta como tal, con "Usar este" y "Es otro libro"                   | Hoy diría "Ya tienes este tomo", que con el archivo perdido confunde   |

Sin pruebas con usuarios, las heurísticas son un criterio, no una certeza.

**Cómo se entra y se sale:** la maleta sale volando de su cajón a la pantalla y vuelve a él, como las carpetas. Al respaldar, los libros entran en ella; al sumar, salen. Con "Quitar animaciones", todo es inmediato.

## Archivo de respaldo

- Se llama `raccoontail-2026-12-29.zip`. Es un zip normal, que se puede abrir en la PC:

  ```text
  raccoontail-2026-12-29.zip
  ├── respaldo.json   todos los datos, en texto legible
  └── portadas/       las imágenes
  ```

- `respaldo.json` lleva el número de versión del formato y la fecha. Un respaldo de un formato más nuevo que la app no se abre: se pide actualizarla.
- Nada se identifica con números internos: los archivos, por su huella; los tomos, por su serie y número; las series, por su obra del catálogo o por su título y tipo.
- Lleva lo que dice la lista "Entra" de [Sincronización y respaldo](../../sincronizacion-y-respaldo.md#qué-lleva-el-respaldo), y además, por decisión de Claude:
  - **Favoritas**, que se agregaron después de aquel documento.
  - **Archivos ignorados**, con su motivo. Sin ellos, volverían todos a la revisión.
  - **Libros sueltos** con progreso, aunque no estén en ningún tomo.
  - **Los datos de la obra** con la que se identificó cada serie. Pesan menos de 1 KB, y sin ellos la serie tendría que identificarse otra vez.
- No lleva nombres de carpetas, direcciones de archivos ni búsquedas recientes.

## Sumar un respaldo

Primero se lee y se comprueba el archivo entero, y se calcula el resumen sin tocar nada. Al confirmar, todo se guarda en una sola operación: si algo falla, la biblioteca queda como estaba.

Además de las [reglas ya decididas](../../sincronizacion-y-respaldo.md#importar-sobre-datos-que-ya-existen), por decisión de Claude:

- **Nombre y obra de una serie que ya está:** se quedan los del celular; los demás títulos se suman.
- **Favorita** si lo era en cualquiera de los dos.
- **Archivo que en el celular espera en la revisión** y en el respaldo tiene tomo: entra en su tomo, sin revisarlo.
- **Archivo ignorado en uno y con tomo en el otro:** se queda con tomo, porque combinar nunca quita nada.
- **Un marcador es repetido** si está en la misma página del mismo archivo.
- **Fechas del futuro:** cuentan como el momento de sumar el respaldo. Así, un reloj adelantado no gana siempre.

Usar dos veces el mismo respaldo no cambia nada la segunda vez.

## Respaldo automático de Android

La app deja escrito su propio archivo de respaldo, el mismo de arriba, en una carpeta privada. Android copia **solo esa carpeta** a la cuenta de Google.

```mermaid
flowchart LR
    A[Se sale de la app con cambios] --> B[La app escribe su respaldo]
    B --> C[Android lo copia, como mucho una vez al día]
    C --> D[Se reinstala la app y Android devuelve el archivo]
    D --> E[Al abrirla, la app lo suma sola]
    E --> F[El estante aparece y se piden las carpetas]
```

- Se suma solo si la biblioteca está vacía. No pregunta: no hay nada que combinar.
- Android no copia nada si se pasa de 25 MB. El archivo automático lleva hasta 20 MB de portadas: primero las elegidas a mano, que no se recuperan solas, y luego las de lo último que se leyó, hasta donde quepan. El exportado las lleva siempre todas.
- La pantalla no afirma que la copia de Google funcione, porque la app no puede saberlo.

## Volver a enlazar

- **Mismo archivo:** al elegir la carpeta, la revisión lo reconoce por la huella y sigue en su página. Esto ya funciona hoy con los archivos que se mueven.
- **Otro archivo del mismo tomo:** se agrega al tomo en el mismo porcentaje. El que falta se conserva con sus marcadores, por si vuelve.
- **Sin carpetas pero con libros:** la pantalla principal muestra el estante y el aviso. Hoy muestra la primera vez y taparía lo recuperado.
- La primera revisión de carpetas tampoco tapa el estante si ya tiene libros.

## Datos y código

- **Migración 7:** `volume` gana la fecha del último cambio de estado. "Gana el cambio más reciente" la necesita y hoy no se guarda. En los tomos que ya existen queda vacía y pierde frente a una con fecha.
- Un archivo recuperado aún no tiene dirección en este celular. Se guarda con una provisional (`backup:` y su huella) y como no encontrado, y se sustituye al enlazarlo.
- El formato y las reglas de combinación van en `core-domain`, en Kotlin puro: los reutilizará la sincronización. Leer y escribir el zip y la base de datos va en `data`, y las pantallas, en `app/backup/`.
- Al leer un zip se limitan su tamaño y sus nombres de archivo: puede venir de cualquier parte.

## Enfoques descartados

- **Que Android copie la base de datos entera:** no hay que escribir ningún archivo, pero se lleva la revisión, las consultas y direcciones de carpetas que en otro celular no sirven. Además habría dos formas de recuperar que probar.
- **Un respaldo que Android pida en el momento** (`BackupAgent`): iría siempre al día, pero en Android 15 y anteriores la app arranca a medias, sin las piezas que necesita para leer la colección.
- **"Reemplazar todo" al importar:** contradice que combinar nunca borra.

## Pruebas

- Automáticas: ida y vuelta (exportar, vaciar e importar deja lo mismo), cada regla de combinación, sumar dos veces, archivo dañado, formato más nuevo y migración.
- En el celular, con la copia de prueba (`-PcopiaDePrueba`) para no arriesgar la biblioteca real:
  - Desinstalar, reinstalar con `adb install` y recuperar la colección, con la copia de Google y con el archivo exportado.
  - Exportar en un celular e importar en otro. Con uno solo, se hace entre la app real y la copia de prueba.

## Miniaturas de las portadas

El documento aprobado el 20-12-2026 las dejaba fuera porque "se recuperan solas" del EPUB. Pero en un celular nuevo el EPUB todavía no está, así que esos tomos saldrían sin portada justo cuando más ayuda reconocerlos. En la copia del 24-12-2026, los 5 tomos tenían la portada del archivo.

El respaldo incluye una miniatura de 240 puntos de ancho, que se cambia por la portada completa al enlazar el archivo.

**Medido el 02-01-2027** en la PC, con el código de la app y bibliotecas simuladas a partir de la copia del 24-12-2026. Corrige la primera estimación (22 KB y unos 900 tomos), que incluía una portada mucho más pequeña que las demás:

- Una miniatura pesa 30 KB de media, y los datos de cada tomo, 0,4 KB ya comprimidos.
- Las miniaturas caben en el respaldo automático hasta unos 650 tomos. Si además el 10 % lleva una portada elegida a mano, que va entera, hasta unos 500.
- Pasado ese punto van las que quepan. Con 3000 tomos, el automático pesa 21 MB y el exportado, 92 MB; con un 10 % de portadas elegidas a mano, 21,1 MB y 119 MB.
- Del tomo cuya portada no cabía se guarda de dónde venía: del archivo o del catálogo. Así la app la repone al elegir las carpetas o al descargarla. Si era una elegida a mano, el tomo vuelve a la de su archivo.

La muestra sigue siendo pequeña: 5 portadas y 5 ilustraciones a color, repetidas.

## Fuera de alcance

- Google Drive manejado por la app y sincronización con la web.
- Deshacer un respaldo ya sumado.
- Proteger el archivo con contraseña.
