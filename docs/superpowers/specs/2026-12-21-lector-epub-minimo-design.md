# Diseño del lector EPUB mínimo

Fecha de redacción: 21-12-2026

Diseño de la sesión 2 (issue 2): abrir y leer un EPUB con Readium. Estado: aprobado por el usuario el 21-12-2026. Parte de [Arquitectura](../../arquitectura.md), [Formatos de archivo](../../formatos-de-archivo.md) e [Interfaz y navegación](../../interfaz-y-navegacion.md).

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [Qué ve el usuario](#qué-ve-el-usuario)
- [Cómo se reparte](#cómo-se-reparte)
- [Errores](#errores)
- [Pruebas](#pruebas)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

Saber pronto si Readium aguanta los EPUB de fans del usuario, antes de construir la voz y la biblioteca encima.

Termina cuando el usuario lee un EPUB de fans real sin errores y, al reabrirlo, vuelve a la misma página.

## Enfoques

| Enfoque                               | A cambio de                                                          | Resultado                         |
| ------------------------------------- | -------------------------------------------------------------------- | --------------------------------- |
| Lector clásico de Readium 3.4.0       | Usa un _fragment_, una pieza anterior a Compose, que hay que encajar | **Elegido**: es el estable        |
| Lector nuevo de Readium, para Compose | Experimental: no se sabría si un fallo es del EPUB o del lector      | Descartado por ahora              |
| Lector propio                         | Meses de trabajo                                                     | Descartado antes, en Arquitectura |

## Qué ve el usuario

- **Pantalla principal:** botón provisional "Abrir EPUB", que abre el selector de archivos de Android, y "Seguir leyendo" si ya se abrió un libro. Los dos se quitan cuando exista la biblioteca, porque en el MVP los libros entran solo desde carpetas vigiladas.
- **Lectura:** modo paginado, con el texto a pantalla completa. Los bordes pasan página y también se desliza. Con las animaciones del sistema apagadas, tocar los bordes no anima.
- **Controles:** el centro muestra u oculta Atrás, el título, el porcentaje e Índice. Apariencia, Escuchar y marcadores no aparecen hasta que funcionen.
- **Índice:** pantalla completa con los capítulos; marca el actual. Si el libro no trae índice, lo dice.

## Cómo se reparte

- `data`: guarda la posición de cada archivo y el último libro abierto, en DataStore. La posición es el texto JSON del `Locator` de Readium. En la sesión 4 pasa a Room.
- `reader`: abre el archivo, muestra las páginas, los controles y el índice.
- `app`: botones de entrada, permiso duradero sobre el archivo elegido y ruta de navegación.

Hilt está decidido en Arquitectura, pero hoy hay una sola pieza que conectar: se crea a mano y Hilt entra con la base de datos, en la sesión 4.

## Errores

Un archivo dañado o que no es EPUB, uno protegido con DRM y uno que ya no se puede leer muestran cada uno su mensaje y un botón para volver.

## Pruebas

- Automáticas, en la PC: posición guardada, orden y capítulo actual del índice, y apertura de un EPUB pequeño creado por la propia prueba, además de un archivo que no es EPUB.
- A mano, en el celular: el EPUB de fans del usuario, que no entra al repositorio.

## Fuera de alcance

Apariencia, cascada, ilustraciones a pantalla completa y marcadores (sesión 9) y voz (sesión 3).
