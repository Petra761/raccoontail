# Diseño de la búsqueda y las portadas

Fecha de redacción: 24-12-2026

Diseño de la sesión 8b (issue 13): encontrar un libro por cualquiera de sus nombres y elegir la portada de un tomo. Estado: aprobado por el usuario el 24-12-2026; lo marcado como "decisión de Claude" se concretó al escribir este documento. Parte de [Interfaz y navegación](../../interfaz-y-navegacion.md) y [Biblioteca y estantes](../../biblioteca-y-estantes.md).

## Índice

- [Objetivo](#objetivo)
- [Búsqueda](#búsqueda)
- [Cambiar portada](#cambiar-portada)
- [Datos](#datos)
- [Enfoques descartados](#enfoques-descartados)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

- Encontrar una serie aunque el nombre que se recuerda no sea el que muestra la app, y abrir un tomo concreto sin pasar por su ficha.
- Que un tomo pueda llevar la portada que el usuario prefiera, y que ninguna acción posterior de la app se la quite.

## Búsqueda

La pantalla (V06) sigue el [wireframe 02](../../diagramas/wireframes/02-estante-y-busqueda.png).

**Qué coincide:**

- Da igual el orden de las palabras, las mayúsculas, las tildes y los signos. Cada palabra puede ser solo una parte de otra ("heroi").
- Todas las palabras deben estar en un mismo título de la serie o en un mismo nombre de archivo. No se corrigen erratas.
- Si lo escrito termina en un número de tomo ("makeine 3", "makeine tomo 3"), también se busca el título sin él.

**Qué se muestra:**

- **Series:** las que coinciden por un título. Si no es el principal, dice cuál. Si solo coincide el nombre de un archivo, la serie sale con ese nombre (decisión de Claude: así se encuentra siempre por el archivo).
- **Tomos:**
  - El del número escrito.
  - El del archivo que coincide, si es uno solo. Con varios, basta la serie (decisión de Claude: un nombre de grupo de traducción llenaría la lista).
  - Sin número, el tomo por el que se va, si coinciden 3 series o menos y la serie no está terminada (lo último es decisión de Claude).
- **Libros sueltos:** con los tomos, y se abren con un toque.
- **En revisión:** un aviso con cuántos coinciden. Lleva a la revisión.
- **Orden** (decisión de Claude): primero los títulos que empiezan por lo escrito; después, lo más reciente.

Tocar un tomo lo abre; mantenerlo pulsado abre su menú. La parte del texto que coincide va resaltada.

**Búsquedas recientes:** las 8 últimas, con el campo vacío. Se guardan al abrir un resultado o al pulsar buscar en el teclado, y se borran de una en una.

## Cambiar portada

"Cambiar portada" está en el menú del tomo (V08) y abre una hoja (V33): [wireframe 09](../../diagramas/wireframes/09-cambiar-portada.png).

- **Del archivo:** una por cada archivo del tomo que traiga portada, con su idioma si hay varias.
- **Del catálogo:** solo si la serie está identificada y su obra tiene portada. Si falta, se descarga al abrir la hoja.
- **Tu imagen:** la última que eligió el usuario. Sigue ahí aunque se ponga otra.
- **Elegir imagen:** abre el selector de fotos de Android, que no pide permisos. La app guarda su propia copia, reducida a unos 600 puntos de ancho.
- **La actual:** solo si no es ninguna de las anteriores, por ejemplo tras reemplazar el archivo (decisión de Claude).

Tocar una la pone al momento, cierra la hoja y avisa con "Deshacer". Si la imagen no se abre o la del catálogo no se descarga, se explica y la portada no cambia. La imagen se ve recortada por el centro.

**La portada elegida se conserva:**

- Al deshacer una identificación o una aprobación, se queda la que se eligió mientras tanto. La del catálogo es la excepción: era de la obra que se deshace.
- Al unir dos series con el mismo tomo, gana la imagen del usuario.

## Datos

- No hay tablas ni columnas nuevas: `cover_source` ya admite `USER`. Al cambiar `cover_path`, `spine_color` queda en `null` y se calcula otra vez.
- Las imágenes del usuario se guardan junto a las demás portadas, como `user_<tomo>_<momento>.jpg`. Un nombre nuevo cada vez evita que se vea la anterior. Al guardar una se borran las más antiguas, menos la última y la que está puesta.
- Las búsquedas recientes van en DataStore, como los ajustes del estante.

## Enfoques descartados

- **Buscar con SQL o con un índice de texto:** el estante ya está en memoria, y las consultas no entienden las tildes ni los tomos. Solo compensaría con miles de libros.
- **Pantalla de portada con "Guardar":** se ve más grande, pero suma un toque y una pantalla, y "Deshacer" ya cubre el error.

## Fuera de alcance

- Corregir erratas al buscar.
- Buscar dentro del texto de los libros o en los catálogos.
- Recortar la imagen a mano.
