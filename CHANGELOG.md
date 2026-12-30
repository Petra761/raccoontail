# Registro de cambios

Fecha de redacción: 20-12-2026

Cambios de cada versión publicada en `master`. Sigue el formato de [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y las versiones usan [semver](https://semver.org/lang/es/).

## Sin publicar

### Agregado

- Apariencia del lector: letra, tamaño, interlineado, márgenes y fondo, con el texto cambiando a la vista. Vale para todos los libros.
- La hoja de apariencia enseña lo que cambia: el párrafo que se lee no se mueve, la hoja se aparta al arrastrar una regla y la página señala el alto de la letra, los renglones o los márgenes.
- Lectura en cascada, además de por páginas.
- Ilustraciones a pantalla completa, con sus colores intactos: zoom, giro de las horizontales y una miniatura que marca la parte visible.
- Marcadores: una cinta en la página y su lista en el índice, con "Deshacer" al borrar.
- La barra de progreso se divide en las partes del libro y dice adónde se salta al arrastrarla.
- Fin del tomo: al pasar de la última página muestra el que sigue y lo abre, o dice cuál falta.
- "Cambiar archivo" e "Identificar libro" desde el lector.
- "Quitar de la biblioteca" en la ficha de cada serie. Los archivos siguen en su carpeta y se pueden recuperar en Ajustes.
- Respaldo: "Respaldar ahora" guarda en un archivo la lista de libros, el avance, los marcadores y los ajustes. Al usarlo en otro celular se suma a lo que haya, sin borrar nada, y antes dice qué va a cambiar.
- Respaldo automático con la copia de seguridad de Android: al reinstalar la app, el estante vuelve solo y pide elegir las carpetas.
- "Volver a enlazar" un tomo cuyo archivo no se encuentra, con el mismo archivo o con otro. Si en la revisión aparece otro archivo de ese tomo, se puede usar en el mismo punto.
- Animaciones que explican lo que pasa: la portada crece y se abre sobre la página, hacia el lado que le toca a cada libro, y al salir vuelve a su sitio; los libros aprobados saltan de su caja, y en la primera revisión van llenando la repisa. Con "Quitar animaciones" todo es inmediato.

### Cambiado

- El lector tiene aspecto propio, con piezas de libro, y toma los colores de la portada de cada tomo.
- El resto de la app comparte ese aspecto: repisas y escaparates en el estante y la búsqueda, cajas de cartón en la revisión, un mueble con cajones en Ajustes, y barras, botones, campos, avisos e iconos propios. La ficha, el menú de un tomo y su identificación toman los colores de su portada.
- El mini reproductor enseña el libro tumbado, con la pausa en su faja y los colores de la obra.
- Los libros se abren antes: el archivo se empieza a leer al tocar la portada.
- Al identificar un libro, la portada se elige arriba, junto a la obra.
- Un libro que no se abre enseña qué le pasa: si falta, está dañado o está protegido.

## 0.2.0 - 26-12-2026

### Agregado

- Modelos de la colección (series, tomos y estados) y sus reglas: el estado solo avanza, qué tomo sigue y qué aparece en "Continúa leyendo".
- Base de datos de la colección con Room.
- Carpetas del usuario: se eligen con el selector de Android y la app encuentra sus EPUB, también en subcarpetas, sin escribir en ellas. Un libro movido o renombrado conserva su progreso.
- La app busca libros nuevos al abrirse, con "Buscar libros nuevos ahora" y una vez al día mientras el celular carga.
- Pantallas de Ajustes y Carpetas.
- Importación: cada EPUB nuevo se reconoce por sus datos internos, su nombre y su carpeta, y se propone con su serie, tomo, autor, idioma y portada.
- Revisión de libros nuevos: aprobar uno, una serie o todos los listos, con "Deshacer"; completar datos a mano; agregar o reemplazar un tomo que ya está, conservando el avance; ignorar copias y archivos que no se abren.
- Catálogos en línea: la app busca cada libro nuevo en AniList, MangaUpdates u Open Library y propone su serie y su portada. Si hay varias posibles, se elige.
- "Identificar libro" e "Identificar serie": corregir a mano qué obra es, con qué nombre se ve, el tomo y la portada. También sirve para sacar un solo tomo de una serie equivocada.
- Cada serie muestra dos nombres, para reconocerla por el romanizado o por el inglés.
- Sin internet la app funciona igual; las consultas pendientes salen solas al volver la conexión. Lo ya aprobado no cambia: llega como sugerencia.
- RaccoonTail aparece en "Abrir con" al tocar un `.epub` en otra app.
- Archivos ignorados en Ajustes, con "Recuperar".
- Estante: cada serie es una repisa, con los tomos leídos de lomo, el que se lee con su porcentaje en una faja y el siguiente con "Sigue". El color del lomo sale de la portada, y se puede elegir ver solo portadas.
- "Continúa leyendo": una tarjeta por serie en curso, con el tomo actual y el que sigue. Un toque abre el libro.
- Cuatro vistas del estante (por serie, cuadrícula, solo portadas y lista), orden por última actividad o alfabético, y filtros por favoritos, tipo y estado.
- Favoritos: un corazón en la ficha de cada serie o libro suelto.
- Los tomos pasan solos a "Leyendo" tras 2 minutos de lectura o de voz, y a "Terminado" al llegar al final o al empezar el siguiente. También se cambian a mano, hasta un tomo o la serie entera, y se puede deshacer.
- Ficha de serie con el estado, el progreso y los idiomas de cada tomo. Si un tomo tiene varios archivos, pregunta cuál leer la primera vez.
- Mini reproductor: pausa, sigue o detiene la voz desde cualquier pantalla fuera del lector.
- Búsqueda en la biblioteca: encuentra una serie por cualquiera de sus títulos o por el nombre del archivo, y un tomo por su número ("makeine 3"). Recuerda las últimas búsquedas, que se pueden borrar.
- "Cambiar portada" en el menú de cada tomo: la del archivo, la del catálogo o una imagen del celular. Se puede deshacer, y el lomo toma el color nuevo.

### Cambiado

- La posición de lectura se guarda en la base de datos. La que ya estaba guardada se conserva al actualizar.
- La pantalla principal ya no tiene series de ejemplo: guía para elegir la primera carpeta, muestra el avance de la primera revisión y avisa de los libros nuevos o de una carpeta sin acceso.
- La app pide permiso de internet, solo para los catálogos. El lector corta las conexiones web que intente abrir el código de un libro.
- Los botones "Abrir EPUB" y "Seguir leyendo" ya no están: un archivo suelto se abre con "Abrir con", y lo que se estaba leyendo, desde "Continúa leyendo".

## 0.1.0 - 22-12-2026

### Agregado

- Documentación de decisiones: formatos, biblioteca, plataforma, arquitectura, voces y respaldo.
- Kit de marca en `docs/brand/`.
- Logo animado en los seis temas de color, suelto y como portada, con versión quieta para "reducir movimiento".
- Logo animado en la app de Android (`AnimatedLogo`), para las pantallas de espera.
- Archivos base del repositorio, licencia GPL-3.0 y skills de Android y Gradle.
- Esqueleto de la app de Android en `apps/android/`: los 8 módulos de la arquitectura, catálogo de versiones y plugins de convención, tema `tinta` claro y oscuro, icono adaptable, pantalla principal con accesos a búsqueda, ajustes, revisión y ficha de serie, todavía vacías (Navigation 3), y pantalla de borde a borde.
- Lector EPUB mínimo con Readium: abrir un archivo elegido a mano, modo paginado, índice de capítulos y posición recordada al cerrar la app. Las notas se leen en un panel y, tras saltar a otra parte, un botón vuelve a la página anterior.
- Lectura en voz alta con la voz del sistema: sigue con la pantalla apagada o fuera de la app, resalta la frase, pasa las páginas y se controla desde el lector, la notificación y la pantalla de bloqueo. Velocidad ajustable, "Leer desde aquí" e "Ir a la voz".
- Formato con ktlint (Spotless) y Android Lint.
- Workflow de CI para el PR de `develop` a `master`.
