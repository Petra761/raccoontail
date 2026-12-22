# Reglas del proyecto RaccoonTail

Fecha de redacción: 20-12-2026

Lector de libros digitales con lectura en voz alta, pensado para light novels. El MVP es una app nativa de Android en Kotlin. Las decisiones aprobadas están en `docs/`; léelas antes de proponer algo que las toque.

## Repositorio

- `apps/`: un entregable por carpeta (`android/` es el MVP; `web/`, `landing/` y `api/` llegan después).
- `docs/`: documentación, diagramas y el kit de marca en `docs/brand/`.
- `docs/diagramas/`: una subcarpeta por tipo de diagrama: `base-de-datos/` (DBML), `wireframes/` (PNG generados desde HTML con su `build.sh`) y, cuando se hagan, `secuencia/`, `casos-de-uso/` y `despliegue/`. Cada subcarpeta se crea con su primer diagrama.
- `tmp/`: temporales para el usuario, fuera de git.
- `.claude/skills/`: skills oficiales de Android y Gradle instaladas para este proyecto (`skills-lock.json` permite restaurarlas con `npx skills install`).

## Ramas y versiones

Proyecto de una sola persona.

- `master`: producción. Solo recibe PR desde `develop`. Cada PR lleva una versión nueva con semver y su título la nombra (ej. `v0.1.0`). El tag se crea al unirlo.
- `develop`: integración. Las ramas de trabajo se unen aquí con merge local, sin PR.
- Ramas de trabajo desde `develop`, con prefijo: `feature/`, `fix/`, `docs/`, `chore/`.
- Nunca push, PR, merge remoto ni tag sin autorización explícita para esa operación concreta.
- Cada versión se anota en `CHANGELOG.md`.

## Commits y PR

- Los commits **no** llevan `Co-Authored-By` ni firma del asistente.
- La atribución a Claude va solo al final de la descripción de cada PR.
- En los PR, `Closes #N` si el issue queda resuelto del todo; `Refs #N` si avanza en parte.

## CI

Un solo workflow, que corre solo en el PR de `develop` a `master`: formato, lint, build y pruebas. Detecta qué partes cambiaron en un job inicial y salta el resto con `if`. Está en `.github/workflows/ci.yml`; al agregar una parte nueva (web, API), se le suma su job y su regla de detección.

## Código

- El usuario revisa el código pero no lo escribe y está aprendiendo Android: el código debe entenderse sin ayuda, y las decisiones se explican en lenguaje llano.
- Estructura según la guía oficial de arquitectura de Android.
- Nombres en el código en inglés; comentarios y documentación en español.

## Formato

- Markdown y JSON usan Prettier con la configuración de `.prettierrc` (el editor del usuario formatea al guardar). Después de crear o editar uno de esos archivos, pasar `npx prettier@3 --write <archivo>` para que guardar no genere cambios.
- `.prettierignore` deja fuera las skills de terceros, los archivos que genera el script de la marca y `apps/`.
- Kotlin usa ktlint (estilo de Android Studio, reglas en `.editorconfig`) a través de Spotless. Después de crear o editar código Kotlin o scripts `.gradle.kts`, pasar `./gradlew spotlessApply` desde `apps/android/`. No cubre `settings.gradle.kts` ni `build.gradle.kts` de la raíz de `apps/android/`: esos se formatean a mano con el mismo estilo. Antes de dar un cambio por terminado, `./gradlew build` debe pasar: incluye Android Lint con los avisos tratados como errores.

## Licencias

- Código: GPL-3.0 (`LICENSE`).
- Logo, nombre y kit de marca: todos los derechos reservados (`docs/brand/LICENSE.md`). La fuente DynaPuff conserva su licencia OFL.
