# Voces

Fecha de redacción: 20-12-2026

Documento de decisiones sobre con qué motor y qué voces gratuitas lee RaccoonTail los libros en voz alta, cómo se deja abierta la puerta a más motores y qué aprendimos de las pruebas de escucha. Estado: aprobado por el usuario el 20-12-2026.

## Índice

- [Contexto](#contexto)
- [Decisiones](#decisiones)
- [Conceptos en lenguaje llano](#conceptos-en-lenguaje-llano)
- [Opciones gratuitas evaluadas](#opciones-gratuitas-evaluadas)
- [Pruebas de escucha](#pruebas-de-escucha)
- [Enfoques considerados](#enfoques-considerados)
- [Dónde encaja la voz en la app](#dónde-encaja-la-voz-en-la-app)
- [Idioma de la voz](#idioma-de-la-voz)
- [Controles de la voz](#controles-de-la-voz)
- [Nombres japoneses, honoríficos y onomatopeyas](#nombres-japoneses-honoríficos-y-onomatopeyas)
- [Alcance del MVP](#alcance-del-mvp)
- [Temas que quedan fuera de este documento](#temas-que-quedan-fuera-de-este-documento)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

## Contexto

Este documento parte de las decisiones aprobadas en [Formatos de archivo](./formatos-de-archivo.md), [Biblioteca y estantes](./biblioteca-y-estantes.md), [Plataforma](./plataforma.md) y [Arquitectura](./arquitectura.md): una app nativa de Android en Kotlin, cuyo MVP lee EPUB con voz básica, sin internet y con la pantalla apagada. La voz vive en un servicio propio del módulo `voice`, que usa el navegador de voz de Readium y Media3, y deja el motor enchufable.

Datos aportados por el usuario:

- Lee light novels en español y en inglés, muchas veces traducciones de fans.
- Quiere voces que suenen lo más naturales posible, no robóticas, y que lean las light novels "con sentimiento".
- Con la app que usaba antes, los tartamudeos ("¡P-Por favor!") y las expresiones ("Uwah") sonaban demasiado raros.
- No conoce ninguna voz en particular como referencia.
- Quiere que el usuario pueda elegir la voz que más le guste, sumando proveedores gratuitos con el tiempo, empezando por la de Google.
- Vio que existen proyectos de código abierto para crear voces.
- No es experto técnico, por lo que este documento explica cada concepto en lenguaje llano.

## Decisiones

1. La voz del MVP es la **voz de Google que trae Android**, gratuita y sin internet.
2. La puerta queda abierta: el motor de voz es una **pieza intercambiable**, y con el tiempo se suman **más proveedores gratuitos** para que el usuario elija la voz que prefiera.
3. El objetivo a largo plazo es una voz **lo más orgánica posible**, que lea light novels con naturalidad y sentimiento. Se retoma en una sesión aparte.
4. **Supertonic 3** es el primer candidato para sumar después del MVP: fue la mejor en las pruebas de escucha, y el usuario prefirió su **voz 1**.
5. Para la manera de escribir los casos difíciles antes de leerlos, el usuario eligió en las pruebas: tartamudeo como **sílaba repetida y unida** ("Po-po-por favor"), y **interjecciones y puntos suspensivos tal cual**. Lo validó con Supertonic, no con Google (ver [Nombres japoneses, honoríficos y onomatopeyas](#nombres-japoneses-honoríficos-y-onomatopeyas)).
6. Los servicios en línea no entran en el MVP, porque la voz debe funcionar sin internet. Quedan como posibles proveedores futuros, no descartados.
7. Nada de lo propuesto se descarta: el MVP solo define qué llega primero.

## Conceptos en lenguaje llano

| Concepto              | Qué es                                                                                                                  |
| --------------------- | ----------------------------------------------------------------------------------------------------------------------- |
| Motor de voz          | El programa que convierte texto en voz. Cada motor trae una o varias voces                                              |
| Voz del sistema       | Motor instalado en el celular que cualquier app puede usar. En Android viene de fábrica el de Google                    |
| Voz dentro de la app  | Motor que viaja dentro de RaccoonTail, con sus modelos descargados en el celular                                        |
| Modelo                | El archivo con lo que la voz "aprendió". Pesa decenas o cientos de megas                                                |
| Proveedor             | Cada fuente de voces que la app sabe usar: el sistema, Supertonic, Piper, un servicio en línea                          |
| Preparación del texto | Paso que arregla el texto antes de entregarlo al motor, por ejemplo cómo se escribe un tartamudeo para que se oiga bien |

## Opciones gratuitas evaluadas

Datos consultados el 20-12-2026. Los pesos de Piper, Kokoro y Supertonic son los de los paquetes de modelos de sherpa-onnx, la herramienta de código abierto usada en la prueba. Ninguna opción tiene medido aún el gasto de batería en un celular (ver pendientes).

| Opción                                | Cómo suena                                                                                 | Sin internet | Peso                                     | Español e inglés                                                                 | Condiciones de uso                                                                   |
| ------------------------------------- | ------------------------------------------------------------------------------------------ | ------------ | ---------------------------------------- | -------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------ |
| Voz del sistema de Google             | Correcta; Google está sumando voces "naturales" de mejor calidad                           | Sí           | Viene con el celular                     | Ambos, con varias voces                                                          | Parte del sistema; no se revisaron sus condiciones                                   |
| Supertonic 3                          | La más natural de la prueba; trae marcas de risa, suspiro y respiración                    | Sí           | 129 MB (versión comprimida)              | 31 idiomas, ambos incluidos; 10 voces                                            | Licencia OpenRAIL-M; sus restricciones concretas no se leyeron                       |
| Kokoro                                | Muy natural en inglés; en español su propia ficha avisa que puede ser floja                | Sí           | 350 MB                                   | Inglés con 28 voces; español con 3                                               | Apache 2.0; usa espeak-ng, que tiene licencia GPLv3                                  |
| Piper                                 | Clara pero más plana                                                                       | Sí           | 67 a 116 MB por voz (21 a 35 comprimida) | Español de España, México y Argentina; inglés                                    | Licencia distinta por voz; hay que revisar la ficha de cada una                      |
| Apps que instalan voces en el sistema | Las de Piper, Kokoro o Supertonic, usadas como si fueran del sistema (HayaiTTS, SherpaTTS) | Sí           | El de las voces que se elijan            | Según la voz                                                                     | HayaiTTS es GPL-3.0 y se instala fuera de Google Play                                |
| Modelos grandes expresivos            | Actúan con emoción (Chatterbox, Qwen3-TTS)                                                 | Sí, en PC    | Demasiado grandes para un celular        | Chatterbox tiene español; Qwen3-TTS controla emoción solo bien en chino e inglés | Chatterbox MIT; Qwen3-TTS Apache 2.0                                                 |
| Edge de Microsoft (en línea)          | Muy natural                                                                                | No           | No aplica                                | Ambos                                                                            | Sin permiso oficial claro para usarlo desde otras apps                               |
| Gemini de Google (en línea)           | Muy expresivo, se le puede pedir un tono                                                   | No           | No aplica                                | Ambos                                                                            | Cuota gratis reportada por usuarios de unas 10 peticiones al día; no alcanza un tomo |

Conclusión de la investigación: hoy ninguna voz gratuita y sin internet "entiende" la emoción en español dentro de un celular. Las que actúan con sentimiento son demasiado pesadas o funcionan solo en línea. Buena parte de lo que suena raro no depende de la voz sino del texto, y eso se puede arreglar con la preparación del texto.

## Pruebas de escucha

Se hicieron tres rondas desechables en la PC, con archivos guardados en `tmp/` (carpeta de temporales, fuera del repositorio). La voz de Google no entró en las rondas: el usuario la escucha en su celular.

| Ronda | Qué se probó                                                                                                               | Resultado                                                                                                                                                                                |
| ----- | -------------------------------------------------------------------------------------------------------------------------- | ---------------------------------------------------------------------------------------------------------------------------------------------------------------------------------------- |
| 1     | Un párrafo de light novel con 3 voces de Piper, 2 de Kokoro y 2 de Supertonic, con el texto tal cual y preparado a mano    | Supertonic fue la mejor. Una letra suelta se deletrea ("P…" se lee "pe"). Los puntos suspensivos no garantizan una pausa. Las pausas entre líneas eran demasiado largas (casi 1 segundo) |
| 2     | Solo Supertonic: variantes de tartamudeo, de "Uwah" y de pausas, y el párrafo con sus 10 voces                             | El usuario eligió la voz 1, el tartamudeo unido ("¡Po-po-por favor!"), "Uwah" tal cual y los puntos suspensivos tal cual. Entre líneas se usaron 0,30 segundos                           |
| 3     | Voz 1 con 22 líneas variadas en español e inglés: honoríficos, nombres con vocales largas, risas, gritos y frases cortadas | Preparada; el usuario decidió cerrar la sesión antes de evaluarla. Queda para la sesión de voces orgánicas                                                                               |

Medido en la PC: Supertonic generó unos 25 segundos de audio en menos de 3 segundos. En un celular será más lento y está sin medir.

## Enfoques considerados

| Enfoque                                           | Qué es                                                                                 | A cambio de                                                                                                    | Resultado                                        |
| ------------------------------------------------- | -------------------------------------------------------------------------------------- | -------------------------------------------------------------------------------------------------------------- | ------------------------------------------------ |
| A. Voz del sistema (Google) con la puerta abierta | El MVP usa la voz de Google mediante Readium; el motor queda como pieza intercambiable | Suena menos natural que Supertonic y lee mal los tartamudeos si no se prepara el texto                         | **Elegido**: lo más simple y estable para el MVP |
| B. Supertonic dentro de la app desde el MVP       | La app trae su propio motor con la voz 1                                               | 129 MB más, licencia por revisar, rendimiento y batería en el celular sin medir, y más trabajo de construcción | Pospuesto: primer candidato después del MVP      |
| C. Servicio en línea                              | Voces de Edge o Gemini por internet                                                    | Exige conexión, contradice el requisito de funcionar sin internet y sus condiciones gratuitas son inciertas    | Fuera del MVP; posible proveedor futuro          |

## Dónde encaja la voz en la app

[Arquitectura](./arquitectura.md) ya fijó que la voz es un servicio del módulo `voice` que usa el navegador de voz de Readium y Media3. Esto responde el pendiente de [Plataforma](./plataforma.md) sobre Readium: Readium se encarga de recorrer el libro, resaltar la frase y seguir en segundo plano, y el motor se enchufa por separado.

```mermaid
flowchart LR
    S[Servicio de voz] --> R[Navegador de voz de Readium]
    R --> P{Proveedor de voz}
    P -->|MVP| G[Voz del sistema: Google]
    P -.->|Después| T[Supertonic dentro de la app]
    P -.->|Después| O[Otros proveedores gratuitos]
```

- **MVP:** Readium trae de fábrica un adaptador para la voz del sistema de Android, así que la voz de Google no necesita una pieza propia.
- **Después:** cada proveedor nuevo es un adaptador que cumple el contrato de motor de Readium. Readium lo documenta, aunque no trae un ejemplo completo de un motor externo.
- Propuesta: si el usuario cambia en los ajustes de Android la voz predeterminada del sistema (por ejemplo, a una app como HayaiTTS), RaccoonTail la usa sin cambios. Elegir la voz desde la propia app llega después del MVP.

## Idioma de la voz

Propuesta, a confirmar al construir:

1. El idioma sale del archivo que se está leyendo: el EPUB declara su idioma por dentro.
2. Si el EPUB no lo declara o viene mal (frecuente en traducciones de fans), se usa el idioma del archivo elegido en el selector del tomo (español o inglés).
3. Si nada de eso existe, se usa el idioma del celular.
4. Más adelante, el usuario podrá cambiar el idioma de la voz por libro.

**Libros que mezclan idiomas:** en el MVP se leen enteros con el idioma del libro. Una palabra o frase en otro idioma (por ejemplo, un término japonés) se pronuncia con la voz del idioma principal. Si el EPUB marca un fragmento con otro idioma, Readium podría cambiar de voz solo para ese trozo; falta comprobarlo con los EPUB del usuario.

## Controles de la voz

Respeta lo aprobado en [Formatos de archivo](./formatos-de-archivo.md) y [Arquitectura](./arquitectura.md).

| Control                                               | Cuándo          |
| ----------------------------------------------------- | --------------- |
| Leer, pausar y continuar                              | MVP             |
| Velocidad                                             | MVP             |
| Resaltar la frase que se lee y seguirla en pantalla   | MVP             |
| Controles en la notificación y la pantalla de bloqueo | MVP             |
| "Leer desde aquí" al hojear mientras suena            | MVP             |
| Elegir voz y proveedor desde la app                   | Después del MVP |
| Saltar de capítulo                                    | Después del MVP |
| Temporizador para dormir                              | Después del MVP |
| Ajustar la pausa entre líneas de diálogo              | Después del MVP |

## Nombres japoneses, honoríficos y onomatopeyas

La preparación del texto es una pieza propia de RaccoonTail, separada del motor: arregla cómo se escriben los casos difíciles antes de leerlos. No se encontró ningún lector que ya lo haga. Las reglas dependen del motor, porque cada uno pronuncia distinto.

Reglas elegidas por el usuario en las pruebas con Supertonic:

| Caso                  | Ejemplo                | Cómo se entrega al motor                        |
| --------------------- | ---------------------- | ----------------------------------------------- |
| Tartamudeo            | "¡P-Por favor!"        | Sílaba repetida y unida: "¡Po-po-por favor!"    |
| Interjecciones        | "Uwah", "Eh…", "Ah…"   | Tal cual                                        |
| Puntos suspensivos    | "Eh… sí"               | Tal cual; el motor decide la pausa              |
| Pausa entre líneas    | Dos líneas de diálogo  | 0,30 segundos, puestos por la app               |
| Virgulilla            | "Fufu~"                | Se quita (propuesta de la ronda 3, sin evaluar) |
| Honoríficos y nombres | "Yanami-san", "Ryuuji" | Tal cual por ahora (sin evaluar)                |

Propuesta para el MVP: probar la regla del tartamudeo con la voz de Google. Si mejora, entra al MVP porque es barata. Si no, la preparación llega con el primer proveedor nuevo.

Para la sesión de voces orgánicas quedan: evaluar la ronda 3, un diccionario de pronunciación para nombres, honoríficos y onomatopeyas, y si el diálogo y la narración deben sonar distinto.

## Alcance del MVP

| Área                  | Entra en el MVP                                                                  |
| --------------------- | -------------------------------------------------------------------------------- |
| Motor                 | Voz del sistema de Android, con Google de fábrica                                |
| Pieza del motor       | Intercambiable, mediante el contrato de motor de Readium                         |
| Idioma                | Del EPUB, o del archivo elegido en el tomo, o del celular                        |
| Controles             | Leer, pausar, velocidad, resaltado de la frase, notificación y "leer desde aquí" |
| Preparación del texto | Solo la regla del tartamudeo, si la prueba con Google la justifica               |
| General               | Sin internet y con la pantalla apagada                                           |

Llega después, sin descartarse:

| Función                                           | Cuándo                        | Razón                                                        |
| ------------------------------------------------- | ----------------------------- | ------------------------------------------------------------ |
| Supertonic 3 dentro de la app, con la voz 1       | Primer proveedor tras el MVP  | Fue la más natural en la prueba; falta medirla en el celular |
| Elegir voz y proveedor desde la app               | Con el primer proveedor nuevo | Antes solo hay una voz que elegir                            |
| Más proveedores gratuitos (Kokoro, Piper y otros) | Después                       | Se suman según calidad y licencia                            |
| Servicios en línea                                | Sin fecha                     | Exigen internet y sus condiciones gratuitas son inciertas    |
| Diccionario de pronunciación y más reglas         | Sesión de voces orgánicas     | Necesita evaluar la ronda 3 y más pruebas                    |
| Saltar de capítulo y temporizador para dormir     | Después del MVP               | Útiles, pero no impiden escuchar                             |

## Temas que quedan fuera de este documento

Cada uno se trata en una sesión aparte, según la regla de una sesión por tema:

- **Voces orgánicas:** continuar las pruebas para que la lectura suene lo más natural posible, empezando por la ronda 3.
- **Organización del código:** más allá de dónde encaja la voz, ya fijado en [Arquitectura](./arquitectura.md).
- **Sincronización y respaldo.**
- **Versión web.**
- **OCR para PDF escaneados.**

## Pendientes y datos sin verificar

- Falta escuchar la voz de Google con los mismos textos de prueba y comprobar si la regla del tartamudeo la mejora.
- Falta medir en el celular del usuario la velocidad y el gasto de batería de cada opción, sobre todo de Supertonic.
- Falta leer las restricciones concretas de la licencia OpenRAIL-M de Supertonic 3 y la ficha de cada voz de Piper que se quiera usar.
- Falta revisar las condiciones de uso de la voz de Google.
- Falta comprobar si Readium cambia de voz en los fragmentos que el EPUB marca con otro idioma, y qué tan bien declaran el idioma los EPUB de fans.
- Falta un ejemplo completo de un motor externo conectado a Readium; es una prueba temprana al sumar el primer proveedor.
- Una reseña de mayo de 2026 reportó que Supertonic en Android a veces se comía palabras en frases cortas. La versión 3 dice haberlo corregido, pero no se pudo verificar en el celular.
- La cuota gratuita de Gemini viene de reportes de usuarios, no de documentación oficial.
- Sigue pendiente, heredado de [Arquitectura](./arquitectura.md), comprobar la voz de Readium en segundo plano durante mucho tiempo con la pantalla apagada.

Fuentes consultadas el 20-12-2026:

- [Guía de voz de Readium 3.1.2](https://readium.org/kotlin-toolkit/3.1.2/guides/tts)
- [Voces del sistema según Readium](https://readium.org/speech/docs/WebSpeech.html)
- [Supertonic 3](https://huggingface.co/Supertone/supertonic-3)
- [Reseña de Supertonic en Android](https://speechcentral.net/2026/05/23/supertonic-tts-android-another-offline-ai-voice-engine-joins-the-open-source-tts-wave/)
- [Voces de Kokoro](https://huggingface.co/hexgrad/Kokoro-82M/blob/main/VOICES.md)
- [Voces de Piper](https://huggingface.co/rhasspy/piper-voices/tree/main/es)
- [Modelos de voz de sherpa-onnx](https://k2-fsa.github.io/sherpa/onnx/tts/all/)
- [HayaiTTS](https://github.com/HayaiApp/HayaiTTS)
- [SherpaTTS en F-Droid](https://f-droid.org/packages/org.woheller69.ttsengine/)
- [Comparativa de modelos para el celular](https://getstream.io/blog/best-on-device-tts-models/)
- [Chatterbox](https://huggingface.co/ResembleAI/chatterbox)
- [Pregunta sobre Edge TTS en Microsoft Q&A](https://learn.microsoft.com/en-us/answers/questions/2392491/unofficial-edge-tts-api)
- [Cuota gratis de Gemini TTS](https://discuss.ai.google.dev/t/ai-studio-generate-speech-gemini-tts-11-3/198051.md)
