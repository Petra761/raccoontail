<div align="center">
  <picture>
    <source media="(prefers-reduced-motion: reduce) and (prefers-color-scheme: dark)" srcset="./docs/brand/repo/hero-tinta-dark-1280x640.png" />
    <source media="(prefers-reduced-motion: reduce)" srcset="./docs/brand/repo/hero-tinta-1280x640.png" />
    <source media="(prefers-color-scheme: dark)" srcset="./docs/brand/repo/hero-tinta-dark-animated.svg" />
    <img src="./docs/brand/repo/hero-tinta-animated.svg" alt="RaccoonTail" width="640" />
  </picture>

  <p><strong>Lector de libros digitales con lectura en voz alta, pensado para light novels.</strong></p>

  <p>
    <a href="https://kotlinlang.org/docs/home.html"><img src="./docs/assets/tech/kotlin.svg" alt="Documentación de Kotlin" height="64" /></a><a href="https://developer.android.com/guide"><img src="./docs/assets/tech/android.svg" alt="Documentación de Android" height="64" /></a><a href="https://developer.android.com/compose"><img src="./docs/assets/tech/jetpack-compose.svg" alt="Documentación de Jetpack Compose" height="64" /></a>
  </p>
</div>

---

## Qué hace

En desarrollo: todavía no hay una versión instalable. La primera versión, una app de Android, va a:

- Leer EPUB desde las carpetas del celular, sin internet y sin modificar los archivos.
- Leer los libros en voz alta, también con la pantalla apagada.
- Ordenar la colección por series y tomos, con portadas y estado de lectura.
- Guardar un respaldo de la colección para no perder el progreso.

---

## Cómo funciona

Todo corre dentro del celular, sin servidor propio: las pantallas usan un núcleo en Kotlin puro, y solo las consultas a catálogos de libros salen a internet.

```mermaid
flowchart LR
    U[Carpetas del celular] --> I[Importación]
    I --> D[(Colección en Room)]
    C[Catálogos en línea] --> I
    D --> P[Pantallas]
    P --> L[Lector con Readium]
    L --> V[Voz en segundo plano]
```

---

## Dónde está

| Carpeta       | Qué contiene                                        |
| ------------- | --------------------------------------------------- |
| `docs/`       | Decisiones aprobadas del proyecto y diagramas       |
| `docs/brand/` | Logo, iconos, portadas y paleta de colores          |
| `apps/`       | Una carpeta por app; la de Android llega con el MVP |

---

## Más detalle

- [Plataforma](./docs/plataforma.md)
- [Arquitectura](./docs/arquitectura.md)
- [Biblioteca y estantes](./docs/biblioteca-y-estantes.md)
- [Voces](./docs/voces.md)
- [Sincronización y respaldo](./docs/sincronizacion-y-respaldo.md)

---

<div align="center">
  RaccoonTail, de Herberth. Código bajo <a href="./LICENSE">GPL-3.0</a>; nombre y logo con <a href="./docs/brand/LICENSE.md">derechos reservados</a>.
</div>
