# Plan del respaldo y la recuperación

Fecha de redacción: 29-12-2026

**Objetivo:** que el usuario no pierda su colección ni su progreso (issue 10).

**Diseño:** [Diseño del respaldo y la recuperación](../specs/2026-12-29-respaldo-y-recuperacion-design.md). El aspecto está en la lámina 26 de los [mockups](../../diagramas/mockups/README.md).

**Ejecución:** en la rama `feature/backup`. Los commits se proponen en una lista al usuario, sin firma del asistente.

## Índice

- [Casos que hay que cuidar](#casos-que-hay-que-cuidar)
- [Tarea 1: formato y reglas](#tarea-1-formato-y-reglas)
- [Tarea 2: base de datos y zip](#tarea-2-base-de-datos-y-zip)
- [Tarea 3: respaldo automático](#tarea-3-respaldo-automático)
- [Tarea 4: pantallas del respaldo](#tarea-4-pantallas-del-respaldo)
- [Tarea 5: volver a enlazar](#tarea-5-volver-a-enlazar)
- [Tarea 6: comprobación y documentos](#tarea-6-comprobación-y-documentos)

## Casos que hay que cuidar

- Un mismo archivo puede estar en un tomo distinto en cada celular: manda la huella y no se duplica.
- Un respaldo puede venir de cualquier parte: se limitan su tamaño y sus nombres, y nada se guarda hasta haberlo leído entero.
- Si algo falla a mitad de sumar, la biblioteca queda como estaba.
- Sumar dos veces el mismo respaldo no cambia nada.
- La primera revisión de carpetas no puede tapar un estante recuperado.

## Tarea 1: formato y reglas

En `core-domain`, paquete `backup`.

- [x] `Library`: la colección sin números internos. `Backup`: la colección, los ajustes, la fecha y la versión del formato.
- [x] `mergeLibraries`: suma dos colecciones con las reglas del diseño. `MergeSummary`: qué cambia, para mostrarlo antes de confirmar.
- [x] Una prueba por regla.

## Tarea 2: base de datos y zip

En `data`, paquete `backup`.

- [x] Migración 7: `volume.status_changed_at`.
- [x] Leer la colección de la base de datos y guardar la que resulta de sumar, en una sola operación.
- [x] Escribir y leer el zip, con sus límites.
- [x] Ajustes del lector, la voz y el estante.
- [x] Prueba de ida y vuelta: exportar, vaciar y sumar deja lo mismo.

## Tarea 3: respaldo automático

- [x] Al salir de la app, escribir el respaldo en su carpeta privada si algo cambió.
- [x] `dataExtractionRules` con esa carpeta y nada más.
- [x] Al abrir tras reinstalar, sumarlo si la biblioteca está vacía.
- [x] Al enlazar un archivo, cambiar su miniatura por la portada completa.

## Tarea 4: pantallas del respaldo

- [x] La maleta, el cajón de Ajustes y la pantalla Respaldo.
- [x] Diálogos: antes de sumar, y archivo que no es un respaldo.
- [x] "Ya tengo un respaldo" en la primera vez, y el aviso de elegir carpetas.

## Tarea 5: volver a enlazar

- [x] "Volver a enlazar" en el diálogo del archivo que falta, con el mismo archivo y con otro.
- [x] En la revisión, otro archivo de un tomo que falta.

## Tarea 6: comprobación y documentos

- [x] `./gradlew build` completo.
- [x] En el celular: desinstalar y recuperar; exportar e importar entre dos bibliotecas.
- [ ] En el celular: claro, oscuro, letra grande y sin animaciones.
- [x] Documentos, diagrama de la base de datos y `CHANGELOG.md`.
