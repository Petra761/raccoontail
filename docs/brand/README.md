# Brand

Fecha de redacción: 20-12-2026

Kit de identidad visual de RaccoonTail: logo, iconos, portadas y paleta. El logo se redibujó con curvas limpias a partir de [la imagen original](./source/logo-original.webp) y se agregaron las rayitas de curiosidad junto a la cola.

Estos archivos no usan la licencia del código: ver la [Licencia del kit de marca](./LICENSE.md).

## Contenido

```text
docs/brand/
├── logo/          Logo suelto en SVG y PNG, con fondo transparente
│   └── with-text/ Logo con el nombre, apilado y horizontal
├── animated/      Logo animado en SVG, con fondo transparente, uno por tema
├── app/           Icono de la app en 1024 px y SVG maestro, una carpeta por tema
├── web/           Favicon, iconos PWA, apple-touch-icon e imágenes para redes (tema principal)
├── repo/          Portada (2:1) y banner (4:1) para el README, una por tema; la portada también animada
├── colors/        Paleta en JSON y en variables CSS
├── explorations/  Hojas comparativas de paletas descartadas o pendientes
├── source/        Imagen original del logo y GIF de referencia de la animación
└── tools/         Script, dibujo del logo, posturas de la cola y la fuente DynaPuff con su licencia
```

## Temas

El tema principal de la primera versión es `tinta`. Los demás son variantes que la app podrá ofrecer. Cada tema de color tiene versión clara y oscura.

| Tema           | Papel             | Tapas     | Lomo      | Cola      | Fondo     |
| -------------- | ----------------- | --------- | --------- | --------- | --------- |
| `tinta`        | Principal         | `#3E5C8E` | `#2C4470` | `#2B2F3E` | `#E6ECF4` |
| `tinta-dark`   | Principal, oscuro | `#5B8DEB` | `#3A66C2` | `#2B3350` | `#141A26` |
| `violeta`      | Variante          | `#6C52A3` | `#50397F` | `#2E2840` | `#ECE8F5` |
| `violeta-dark` | Variante, oscuro  | `#9B7BF0` | `#7450CC` | `#352B52` | `#1A1626` |
| `sakura`       | Variante          | `#CD5F80` | `#B7466A` | `#4D3343` | `#FDE3E9` |
| `sakura-dark`  | Variante, oscuro  | `#F0668F` | `#C23F6B` | `#46304A` | `#1E1620` |

Cada tema tiene además un crema para las páginas delanteras y los anillos de la cola (`paper`) y un tono más oscuro para las páginas traseras (`page-back`). Las rayitas de curiosidad usan el color de las tapas. Los valores completos están en [palette.json](./colors/palette.json) y [palette.css](./colors/palette.css), con un bloque `[data-theme="..."]` por tema.

En los temas oscuros la cola sigue siendo oscura y lleva un borde crema (`tail-outline`) que la separa del fondo. En los temas claros no lleva borde.

## Piezas del logo

Cada pieza está dibujada completa, también la parte que otra tapa, para que no queden rendijas y para poder moverlas por separado en una animación. En los SVG cada una lleva su nombre como `id`, en grupos que van de atrás hacia adelante:

| Grupo         | Piezas                                       | Qué es                                                       |
| ------------- | -------------------------------------------- | ------------------------------------------------------------ |
| `pages-back`  | `page-back-left`, `page-back-right`          | Páginas traseras, en beige                                   |
| `tail`        | `tail-outline`, `tail-rings`, `tail-stripes` | Cola: borde (solo en oscuro), anillos crema, franjas oscuras |
| `pages-front` | `page-front-left`, `page-front-right`        | Páginas delanteras, en crema; tapan la base de la cola       |
| `cover`       | `cover-left`, `cover-right`                  | Tapas                                                        |
| `spine-group` | `spine`                                      | Lomo                                                         |
| `marks`       | `mark-top`, `mark-bottom`                    | Rayitas de curiosidad                                        |

En las versiones de una tinta no hay piezas crema: son huecos transparentes, recortados de las demás.

## Variantes del logo

| Archivo                                | Cuándo usarlo                                  |
| -------------------------------------- | ---------------------------------------------- |
| `logo/raccoontail-logo.svg`            | Logo principal (`tinta`), sobre fondos claros  |
| `logo/raccoontail-logo-<tema>.svg`     | El mismo logo en cada tema                     |
| `logo/raccoontail-logo-mono-ink.svg`   | Una sola tinta sobre claro (sellos, impresión) |
| `logo/raccoontail-logo-mono-white.svg` | Una sola tinta blanca sobre oscuro             |

> **Limitación:** las versiones con fondo transparente tienen partes crema. Sobre blanco puro se pierde el borde de la cola y de las páginas, así que conviene ponerlas sobre el fondo del tema o usar los iconos, que ya traen fondo.

## Logo con nombre

El nombre va en DynaPuff Bold, con "Raccoon" en el color de texto del tema y "Tail" en el color de las tapas. En los temas oscuros "Raccoon" va en crema. Las letras están convertidas a trazados, así que los SVG no necesitan la fuente instalada.

| Archivo                                               | Uso                                                                   |
| ----------------------------------------------------- | --------------------------------------------------------------------- |
| `logo/with-text/raccoontail-stacked.svg`              | Símbolo arriba y nombre abajo; para portadas, splash y redes          |
| `logo/with-text/raccoontail-horizontal.svg`           | Símbolo a la izquierda y nombre a la derecha; para cabeceras y barras |
| `logo/with-text/raccoontail-<disposición>-<tema>.svg` | Lo mismo en cada tema y en las versiones de una tinta                 |
| `repo/hero-<tema>-1280x640.png`                       | Portada del README y vista previa social de GitHub                    |
| `repo/hero-<tema>-animated.svg`                       | Portada con el logo animado                                           |
| `repo/banner-<tema>-1280x320.png`                     | Banner ancho para el README                                           |

La tipografía DynaPuff es de Google Fonts con licencia SIL Open Font License; el texto de la licencia está en [OFL.txt](./tools/fonts/OFL.txt). La fuente solo se usa para el nombre del logo, no para la interfaz.

## Logo animado

La cola va de un lado al otro y vuelve por el mismo camino, en un bucle de 3 segundos sin corte. Las rayitas se apagan y vuelven a crecer desde su punta. El libro no se mueve. El movimiento sigue, cuadro a cuadro, el [GIF de referencia](./source/logo-animated-reference.gif), pero con las formas y los colores del kit.

| Archivo                                | Uso                                                |
| -------------------------------------- | -------------------------------------------------- |
| `animated/raccoontail-logo-<tema>.svg` | Logo animado suelto, con fondo transparente        |
| `repo/hero-<tema>-animated.svg`        | Portada animada, con el nombre y el fondo del tema |

Existe en los seis temas de color. Las versiones de una tinta no tienen animación.

El logo suelto deja espacio arriba, porque la cola en vertical sube más que en el logo quieto. La portada animada tiene el mismo encuadre que la quieta, así que se pueden intercambiar.

### Reducir movimiento

Cada SVG trae dentro el logo quieto y lo muestra solo si la persona pidió reducir el movimiento. Eso funciona con el SVG puesto directo en la página o con `<object>`. Con `<img>`, el navegador puede no pasarle ese ajuste a la imagen, así que hay que ofrecerle la portada quieta:

```html
<picture>
  <source
    media="(prefers-reduced-motion: reduce)"
    srcset="repo/hero-tinta.svg"
  />
  <img src="repo/hero-tinta-animated.svg" alt="RaccoonTail" />
</picture>
```

### En la app de Android

Android no reproduce estos SVG, así que la app dibuja las mismas posturas por su cuenta. El script deja los trazados en `apps/android/app/src/main/res/values/logo_paths.xml` y los dibuja [AnimatedLogo.kt](../../apps/android/app/src/main/kotlin/app/raccoontail/ui/components/AnimatedLogo.kt), en `tinta` claro y oscuro. Los tiempos y el movimiento de las rayitas están escritos en los dos lados: si cambian en `logo_animation.py`, hay que cambiarlos también ahí.

## Icono de la app de Android

El script también genera las capas del icono adaptable de Android en `apps/android/app/src/main/res/drawable/`: `ic_launcher_foreground.xml` (tema `tinta`) y `ic_launcher_monochrome.xml` (para los iconos con el color del sistema). El logo va sin rayitas, que a ese tamaño no se distinguen, y ocupa justo la zona que Android nunca recorta.

El fondo es un celeste vivo (`#8DB8F5`), definido en `colors.xml` de la app: el fondo claro del tema se confundía con los fondos de pantalla claros. Los iconos de los temas claros tienen sus propios colores, más vivos que los del logo, en `ICONS` dentro del script; en la paleta su fondo es `icon-background`. Los iconos de los temas oscuros usan los colores de su tema.

## Logo de la barra de la app de Android

El script genera también el logo con nombre, en horizontal, para la barra superior de la pantalla principal: `ic_logo_horizontal.xml`, en `drawable/` (tema `tinta`) y en `drawable-night/` (tema oscuro).

## Regenerar los archivos

Hay que cambiar o agregar un tema en `THEMES`, dentro de [build_brand.py](./tools/build_brand.py), y volver a ejecutarlo. Las formas del logo están en [logo_geometry.py](./tools/logo_geometry.py). La animación está en [logo_animation.py](./tools/logo_animation.py) y las posturas de la cola en [tail_poses.json](./tools/tail_poses.json); los colores salen del tema, así que un tema nuevo ya sale animado. Si cambia el dibujo de la cola, el script se detiene y avisa que hay que rehacer las posturas.

El script borra y recrea `logo/`, `animated/`, `app/`, `web/`, `repo/` y `colors/`. Desde esta carpeta:

```bash
python3 -m venv .venv && .venv/bin/pip install cairosvg pillow fonttools uharfbuzz skia-pathops
.venv/bin/python tools/build_brand.py
```

## Pendiente

- Iconos de escritorio (`.icns`, `.ico`): dependen de la tecnología que se elija. Para eso sirven los de `app/`.
- A 16 px el logo pierde detalle; si molesta en la pestaña del navegador, conviene un favicon simplificado.
- `web/` usa solo el tema principal.
- El nombre usa el kerning de la fuente sin ajustes manuales; si alguna pareja de letras se ve separada, hay que retocarla.
