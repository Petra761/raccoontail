# Registro de cambios

Fecha de redacción: 20-12-2026

Cambios de cada versión publicada en `master`. Sigue el formato de [Keep a Changelog](https://keepachangelog.com/es-ES/1.1.0/) y las versiones usan [semver](https://semver.org/lang/es/).

## Sin publicar

### Agregado

- Documentación de decisiones: formatos, biblioteca, plataforma, arquitectura, voces y respaldo.
- Kit de marca en `docs/brand/`.
- Logo animado en los seis temas de color, suelto y como portada, con versión quieta para "reducir movimiento".
- Logo animado en la app de Android (`AnimatedLogo`), para las pantallas de espera.
- Archivos base del repositorio, licencia GPL-3.0 y skills de Android y Gradle.
- Esqueleto de la app de Android en `apps/android/`: los 8 módulos de la arquitectura, catálogo de versiones y plugins de convención, tema `tinta` claro y oscuro, icono adaptable, pantalla principal con accesos a búsqueda, ajustes, revisión y ficha de serie, todavía vacías (Navigation 3), y pantalla de borde a borde.
- Lector EPUB mínimo con Readium: abrir un archivo elegido a mano, modo paginado, índice de capítulos y posición recordada al cerrar la app. Las notas se leen en un panel y, tras saltar a otra parte, un botón vuelve a la página anterior.
- Formato con ktlint (Spotless) y Android Lint.
- Workflow de CI para el PR de `develop` a `master`.
