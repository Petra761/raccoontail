# Wireframes

Fecha de redacción: 21-12-2026

Wireframes de baja fidelidad de la app de Android. Muestran estructura, no colores ni tipografía finales. Lo que significa cada número en círculo está en [Interfaz y navegación](../../interfaz-y-navegacion.md).

## Contenido

```text
wireframes/
├── 01-pantalla-principal.png ... 11-fin-y-quitar.png      imágenes generadas, una por grupo de vistas
├── build.sh                                               genera las imágenes desde fuente/
└── fuente/
    ├── base.css                                           estilos comunes
    └── 01-pantalla-principal.html ...                     una fuente por imagen
```

## Cómo regenerar los wireframes

Las imágenes PNG se generan: no se editan a mano. Para cambiar un wireframe, se edita su HTML en `fuente/` y se vuelve a ejecutar el script desde esta carpeta:

```bash
./build.sh
```

Con un número genera solo las que empiezan por él, por ejemplo `./build.sh 07`.

- Necesita Chromium sin ventana. El script usa, en este orden, la variable `CHROME`, el que instala Playwright en `~/.cache/ms-playwright/` o el `chromium` del sistema.
- Necesita internet para cargar los iconos de Tabler Icons (licencia MIT) desde jsDelivr.
- El tamaño de cada imagen sale de la regla `@page` de su HTML.

Se eligió PNG y no SVG porque el SVG convertía cada letra en un trazo y pesaba 1,4 MB por imagen, frente a unos 200 KB del PNG a doble resolución.
