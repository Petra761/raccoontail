# Registro de cambios

Fecha de redacción: 20-12-2026

Cambios de cada versión publicada en `master`. Sigue el formato de [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y las versiones usan [semver](https://semver.org/lang/es/).

## Sin publicar

### Agregado

- Modelos de la colección (series, tomos y estados) y sus reglas: el estado solo avanza, qué tomo sigue y qué aparece en "Continúa leyendo".
- Base de datos de la colección con Room.
- Carpetas del usuario: se eligen con el selector de Android y la app encuentra sus EPUB, también en subcarpetas, sin escribir en ellas. Un libro movido o renombrado conserva su progreso.
- La app busca libros nuevos al abrirse, con "Buscar libros nuevos ahora" y una vez al día mientras el celular carga.
- Pantallas de Ajustes y Carpetas.
- Importación: cada EPUB nuevo se reconoce por sus datos internos, su nombre y su carpeta, y se propone con su serie, tomo, autor, idioma y portada.
- Revisión de libros nuevos: aprobar uno, una serie o todos los listos, con "Deshacer"; completar datos a mano; agregar o reemplazar un tomo que ya está, conservando el avance; ignorar copias y archivos que no se abren.
- Catálogos en línea: la app busca cada libro nuevo en AniList, MangaUpdates u Open Library y propone su serie y su portada. Si hay varias posibles, se elige.
- "Identificar libro" e "Identificar serie": corregir a mano qué obra es, con qué nombre se ve, el tomo y la portada.
- Cada serie muestra dos nombres, para reconocerla por el romanizado o por el inglés.
- Sin internet la app funciona igual; las consultas pendientes salen solas al volver la conexión. Lo ya aprobado no cambia: llega como sugerencia.
- RaccoonTail aparece en "Abrir con" al tocar un `.epub` en otra app.
- Archivos ignorados en Ajustes, con "Recuperar".
- El estante muestra las series aprobadas, y la ficha de cada una, sus tomos en orden. Es una versión provisional.

### Cambiado

- La posición de lectura se guarda en la base de datos. La que ya estaba guardada se conserva al actualizar.
- La pantalla principal ya no tiene series de ejemplo: guía para elegir la primera carpeta, muestra el avance de la primera revisión y avisa de los libros nuevos o de una carpeta sin acceso.
- La app pide permiso de internet, solo para los catálogos. El lector corta las conexiones web que intente abrir el código de un libro.
- "Seguir leyendo" ofrece el libro leído más recientemente, también si fue en voz alta.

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
