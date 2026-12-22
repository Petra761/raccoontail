# Diseño de la lectura en voz alta

Fecha de redacción: 22-12-2026

Diseño de la sesión 3 (issue 3): leer el libro en voz alta en segundo plano. Estado: aprobado por el usuario el 22-12-2026. Parte de [Voces](../../voces.md), [Arquitectura](../../arquitectura.md) e [Interfaz y navegación](../../interfaz-y-navegacion.md).

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [Qué ve el usuario](#qué-ve-el-usuario)
- [Cómo se reparte](#cómo-se-reparte)
- [Límites de Readium 3.4.0](#límites-de-readium-340)
- [Errores](#errores)
- [Pruebas](#pruebas)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

Escuchar un capítulo completo con la pantalla apagada, sin cortes, y controlarlo desde la notificación.

## Enfoques

| Enfoque                                            | A cambio de                                                           | Resultado                         |
| -------------------------------------------------- | --------------------------------------------------------------------- | --------------------------------- |
| Navegador de voz de Readium con reproductor propio | Escribir la pieza que lo une a Media3                                 | **Elegido**                       |
| Adaptador a Media3 que trae Readium                | Sin saltos de frase, sin capítulo actual y sigue hablando en llamadas | Descartado al leer su código      |
| Voz de Android sin Readium                         | Rehacer el recorrido del libro y el resaltado                         | Descartado antes, en Arquitectura |

## Qué ve el usuario

- **Escuchar:** botón nuevo en los controles del lector. La voz empieza en la página visible, resalta la frase y pasa las páginas sola.
- **Barra de voz:** pausa, velocidad (0,75×, 1×, 1,25×, 1,5× y 2×; se recuerda) y detener. Sigue visible al ocultar los demás controles y no tapa el texto: la página le deja sitio.
- **Al hojear:** la voz no se mueve y aparecen "Leer desde aquí" e "Ir a la voz". Mientras hay voz, "Ir a la voz" sustituye a "Volver a donde estabas": las dos deshacen un salto y juntas competirían (heurísticas 3 y 8 de Nielsen).
- **Notificación y bloqueo:** portada, capítulo, título del libro, frase anterior, pausa y frase siguiente. Velocidad y detener, en la vista expandida. Tocarla abre el lector.
- **Posición guardada:** mientras hay voz es la de la voz; al detenerla vuelve a ser la de la página.
- **Llamadas:** la voz se pausa y sigue al colgar.

## Cómo se reparte

- `data`: abre los EPUB y arma su índice (antes en `reader`, ahora lo usan los dos), recuerda la velocidad y el libro de la voz, y define los nombres de los mensajes entre lector y voz.
- `voice`: servicio en primer plano, reproductor propio y notificación.
- `reader`: botón, barra, resaltado y saltos. Maneja la voz con el control de Media3, sin depender de `voice`.
- `app`: dice al lector cuál es el servicio y abre el lector al tocar la notificación.

El motor se cambia con otro `TtsEngineProvider` de Readium, en un solo punto del servicio.

## Límites de Readium 3.4.0

- Sigue hablando durante las llamadas ([issue 856](https://github.com/readium/kotlin-toolkit/issues/856)): el servicio gestiona por su cuenta cuándo ceder el audio.
- Al saltar a otro punto no avisa de la frase nueva hasta la siguiente: "Leer desde aquí" crea de nuevo el navegador de voz.
- Empieza en un párrafo, no en una frase suelta ([PR 845](https://github.com/readium/kotlin-toolkit/pull/845), sin unir).

## Errores

- Falta la voz del idioma: diálogo con "Instalar voz", que abre los ajustes de Android.
- Cualquier otro fallo: mensaje en el lector, que deja volver a intentarlo.

## Pruebas

- Automáticas, en la PC: velocidades, contrato, reproductor y estado del lector.
- A mano, en el celular: un capítulo completo con la pantalla apagada, la notificación y una llamada.
- El texto se lee tal cual viene escrito. La regla del tartamudeo queda para la sesión de voces orgánicas, por decisión del usuario.

## Fuera de alcance

Mini reproductor (V28), que pasa al issue 8; elegir voz, temporizador y saltar de capítulo (después del MVP).
