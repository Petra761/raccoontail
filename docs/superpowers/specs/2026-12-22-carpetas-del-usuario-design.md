# Diseño de las carpetas del usuario

Fecha de redacción: 22-12-2026

Diseño de la sesión 5 (issue 5): elegir carpetas, encontrar sus EPUB y reconocerlos aunque se muevan. Estado: aprobado por el usuario el 22-12-2026. Parte de [Arquitectura](../../arquitectura.md), [Interfaz y navegación](../../interfaz-y-navegacion.md) y [Sincronización y respaldo](../../sincronizacion-y-respaldo.md).

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [Huella](#huella)
- [Revisión de carpetas](#revisión-de-carpetas)
- [Reconocer un archivo](#reconocer-un-archivo)
- [Pantallas](#pantallas)
- [Pruebas](#pruebas)
- [Límites conocidos](#límites-conocidos)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

Que copiar un tomo a una carpeta baste para que aparezca en la app, y que moverlo o renombrarlo nunca haga perder el progreso. La app solo lee: no escribe, mueve ni renombra archivos del usuario.

## Enfoques

**Dónde se ve la lista de EPUB encontrados**, que ningún wireframe tenía:

| Enfoque                            | A cambio de                                                     | Resultado                    |
| ---------------------------------- | --------------------------------------------------------------- | ---------------------------- |
| A. En Revisión                     | La lista es provisional: la sesión 6 la convierte en propuestas | **Elegido** (por el usuario) |
| B. Al tocar una carpeta en Ajustes | Una pantalla más, lejos de donde se lee                         | Descartado                   |

**Dónde corre la revisión:**

| Enfoque                              | A cambio de                                | Resultado   |
| ------------------------------------ | ------------------------------------------ | ----------- |
| A. Una tarea de WorkManager          | Una librería más                           | **Elegido** |
| B. Dentro de la app, con la pantalla | Más simple, pero se corta al cerrar la app | Descartado  |

**Cómo se calcula la huella:**

| Enfoque                            | A cambio de                                                          | Resultado   |
| ---------------------------------- | -------------------------------------------------------------------- | ----------- |
| A. Tamaño más el inicio y el final | No ve un cambio en el centro que conserve el tamaño, salvo en un ZIP | **Elegido** |
| B. Resumen del archivo entero      | Leer todo: lento con archivos grandes                                | Descartado  |

## Huella

Método fijo, que la web debe repetir igual:

1. **Inicio:** los primeros 65 536 bytes, o el archivo entero si es más corto.
2. **Final:** los últimos 65 536 bytes de lo que quede después del inicio, o todo ese resto si es más corto. Puede estar vacío.
3. SHA-256 de inicio y final, uno detrás de otro.
4. La huella es el texto `1-<tamaño en bytes>-<SHA-256 en hexadecimal, en minúsculas>`. El `1` es la versión del método.

Un EPUB es un ZIP: al final lleva un índice con una suma de control de cada archivo interno, así que cambiar un capítulo cambia la huella. CBZ también es un ZIP.

## Revisión de carpetas

- La misma tarea sirve para los tres momentos: al abrir la app, con "Buscar libros nuevos ahora" y una vez al día mientras el celular carga. Nunca corren dos a la vez.
- Entra en las subcarpetas. Cuenta como EPUB lo que termina en `.epub` o lo que Android declara como tal. Se salta lo que empieza con punto: así marca Android los archivos de la papelera.
- Solo calcula la huella de lo nuevo o cambiado; cambiado es que varió el tamaño o la fecha.
- Guarda cada archivo por separado: si se interrumpe, la siguiente continúa.
- Si la carpeta no se puede leer, queda **sin acceso** y sus archivos, como no encontrados. Si vuelve, todo se restablece solo.
- Si falla solo una subcarpeta, en esa vuelta no se marca ningún archivo de la carpeta como no encontrado.

**Agregar carpetas:** una carpeta dentro de otra ya vigilada no se agrega y se avisa cuál la incluye. Si es al revés, la carpeta grande reemplaza a la pequeña. Así ningún archivo aparece dos veces.

## Reconocer un archivo

Orden de cada revisión:

1. Los archivos guardados que ya no están se marcan como no encontrados.
2. Dirección conocida: es el mismo archivo. Si cambió, recibe su huella nueva y conserva el progreso.
3. Dirección desconocida: si la huella es la de un archivo no encontrado o suelto, es ese archivo, que se mudó. Si no, es nuevo.
4. Si un archivo suelto o no encontrado tiene un gemelo presente en una carpeta, se unen: queda el progreso más reciente y se juntan los marcadores. Cubre abrir con "Abrir EPUB" un libro que ya está en la carpeta, y copiar un archivo y borrar el original más tarde.

**Direcciones anteriores:** el lector y la voz identifican el libro por su dirección. Cada archivo recuerda todas las que tuvo (`previous_address`), y un libro que ya estaba abierto sigue guardando su progreso en el mismo registro.

**Al abrir un libro** también se calcula su huella, antes de leer la posición: si ya se conocía por otra dirección, se abre en su página. Al unir gemelos, si el progreso que se descarta iba más adelante, queda como página a la que volver.

Estas dos reglas se corrigieron el 22-12-2026, tras la revisión de la rama. El diseño aprobado recordaba una sola dirección y solo reconocía los libros en la revisión de carpetas: abrir con "Abrir EPUB" un libro ya empezado en su carpeta lo mostraba en la primera página y borraba su progreso.

Dos copias que siguen presentes son dos archivos; proponer ignorar una es de la sesión 6.

## Pantallas

- **Principal:** sin carpetas, "Elige dónde guardas tus libros"; en la primera revisión, logo, barra y "40 de 124 libros" si tarda más de 1 segundo; si no hay EPUB, lo explica y ofrece otra carpeta; con libros, el aviso con su número. Se quitan las series inventadas. "Abrir EPUB" y "Seguir leyendo" siguen, provisionales.
- **Ajustes:** solo Carpetas y "Buscar libros nuevos ahora", que muestra que está buscando y después cuántos encontró. Lo demás llega con su sesión (heurística 8).
- **Carpetas:** nombre, ruta, número de libros y última revisión. "Agregar carpeta", "Volver a elegir" si no hay acceso y "Quitar", con confirmación (heurísticas 5 y 9).
- **Revisión:** nombre y carpeta de cada EPUB encontrado; al tocarlo se abre. Vacía, dice "Todo revisado".

## Pruebas

- En la PC y en CI: huella con valores fijos, migración de la base, cada caso de "Reconocer un archivo", lectura de carpetas con un proveedor de archivos falso y qué muestra la pantalla principal.
- En el celular: elegir una carpeta, mover y renombrar un libro empezado, actualizar la app y reiniciar conservando el permiso. Mide además cuánto tarda la revisión.

## Límites conocidos

- Android no deja elegir la carpeta "Descargas" entera ni la raíz del almacenamiento; una subcarpeta sí.
- Si se borra el tomo 2 y el 3 se renombra con el nombre exacto del 2, la app cree que el 2 cambió de contenido.
- La revisión diaria depende de cuándo Android decida ejecutarla.

## Fuera de alcance

Reconocer obra y tomo, copias exactas en la revisión, archivos ignorados y enlazar a mano un archivo no encontrado.
