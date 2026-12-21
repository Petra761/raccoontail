# Plataforma

Fecha de redacción: 20-12-2026

Documento de decisiones sobre en qué aparatos funciona RaccoonTail, en qué orden y con qué tipo de app se construye el MVP. Estado: aprobado por el usuario el 20-12-2026.

## Índice

- [Contexto](#contexto)
- [Decisiones](#decisiones)
- [Aparatos y orden](#aparatos-y-orden)
- [Enfoques considerados](#enfoques-considerados)
- [Qué exigen las decisiones aprobadas](#qué-exigen-las-decisiones-aprobadas)
- [La versión web](#la-versión-web)
- [Alcance del MVP](#alcance-del-mvp)
- [Temas que quedan fuera de este documento](#temas-que-quedan-fuera-de-este-documento)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

## Contexto

Este documento parte de las decisiones aprobadas en [Formatos de archivo](./formatos-de-archivo.md) y en [Biblioteca y estantes](./biblioteca-y-estantes.md): un MVP que lee EPUB con voz básica, sin internet, desde las carpetas del usuario y sin tocar sus archivos, que consulta catálogos en línea para proponer títulos, con una barra inferior pensada para celular.

Datos aportados por el usuario:

- Lo principal es una app para su celular Android.
- Después quiere una versión web para usar en la PC, que es donde iría la vista de lomos.
- En la PC querría las dos cosas: leer libros guardados en la PC y ver la colección del celular. Los detalles de la web se discuten más adelante.
- Quiere aprender a hacer apps nativas para Android.
- No descarta una versión para iOS en el futuro.

## Decisiones

1. El MVP es una **app nativa de Android escrita en Kotlin** (enfoque A).
2. El orden de aparatos es **Android primero y después una web para la PC**.
3. La web se decide más adelante. Debe poder leer libros de la PC y mostrar la colección del celular. La plataforma elegida no lo impide.
4. **iOS** no entra en el plan actual, pero no se descarta.
5. Escritorio como app instalada y tablets no se plantearon. Quedan sin decidir, no descartados.
6. Una razón explícita de la elección es que el usuario quiere **aprender desarrollo nativo de Android**. El proyecto es también un medio de aprendizaje.
7. Nada de lo propuesto se descarta: el MVP solo define qué llega primero.

## Aparatos y orden

```mermaid
flowchart LR
    A[MVP: app nativa de Android] --> B[Más adelante: web para la PC]
    B -.-> C[Sin fecha: iOS]
```

| Aparato           | Estado                     | Notas                                                 |
| ----------------- | -------------------------- | ----------------------------------------------------- |
| Celular Android   | MVP                        | Uso principal                                         |
| PC por navegador  | Después del MVP            | Vista de lomos; libros de la PC y colección del móvil |
| iPhone y iPad     | No planeado, no descartado | Posible versión futura                                |
| Tablet Android    | Sin decidir                | La app de Android podría funcionar, sin diseño propio |
| App de escritorio | Sin decidir                | La web cubre la PC por ahora                          |

## Enfoques considerados

| Enfoque                                     | Qué es                                                                           | A cambio de                                                                                                                                 | Resultado                                                                      |
| ------------------------------------------- | -------------------------------------------------------------------------------- | ------------------------------------------------------------------------------------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| A. App nativa de Android (Kotlin)           | App hecha con las herramientas propias de Android                                | El día de la web, las pantallas se hacen de nuevo; se reutilizan las decisiones y quizá parte de la lógica                                  | **Elegido**: mejor experiencia en el celular y el usuario quiere aprender esto |
| B. Tecnología web empaquetada para Android  | Pantallas escritas como página web y metidas en una app (por ejemplo, Capacitor) | Carpetas, voz y lectura con pantalla apagada dependen de piezas añadidas; la lectura en segundo plano es lo más delicado; algo menos fluida | Descartado para el MVP; reaprovecharía más trabajo en la web                   |
| C. Multiplataforma (Flutter o React Native) | Una base de código para varios aparatos                                          | Un EPUB es por dentro una pequeña página web, así que terminan mostrándolo en un navegador incrustado; su versión web es la parte más floja | Descartado: suma complejidad sin ventaja frente a A o B                        |
| D. Solo web instalable                      | Página web que se instala como app desde el navegador                            | En Android no puede vigilar carpetas del usuario y la voz suele cortarse al bloquear el celular                                             | Descartado: choca con decisiones aprobadas                                     |

## Qué exigen las decisiones aprobadas

| Exigencia                                          | Viene de               | Cómo responde la app nativa de Android                                                                          |
| -------------------------------------------------- | ---------------------- | --------------------------------------------------------------------------------------------------------------- |
| Leer EPUB, luego PDF y CBZ                         | Formatos de archivo    | Propuesta: apoyarse en Readium, piezas gratuitas y de código abierto para lectores, que abren los tres formatos |
| Voz con herramientas gratuitas                     | Formatos de archivo    | Android trae voces gratuitas que funcionan sin internet; la elección de motor y voces es otro tema              |
| Seguir leyendo en voz alta con la pantalla apagada | Consecuencia de la voz | Una app nativa puede reproducir en segundo plano con controles en la notificación                               |
| Funcionar sin internet                             | Formatos de archivo    | Todo se guarda en el celular; internet solo hace falta para consultar catálogos                                 |
| Leer desde carpetas del usuario sin modificarlas   | Biblioteca y estantes  | El selector de carpetas de Android da permiso de lectura duradero sobre las carpetas elegidas                   |
| Detectar archivos nuevos                           | Biblioteca y estantes  | La app revisa las carpetas elegidas; cómo y cada cuánto se define al construir                                  |
| Consultar AniList, MangaUpdates y Open Library     | Biblioteca y estantes  | Consultas por internet cuando hay conexión, sin requisitos especiales de plataforma                             |
| Barra inferior pensada para celular                | Biblioteca y estantes  | Patrón habitual de Android                                                                                      |
| Respetar "reducir movimiento"                      | Formatos de archivo    | Android expone ese ajuste del sistema a las apps                                                                |

Propuestas sobre cómo se construye, a confirmar al planificar:

- Las pantallas se hacen con **Jetpack Compose**, la forma actual que recomienda Google para apps nativas de Android.
- La app se instala directamente en el celular del usuario. Publicarla en Google Play queda para después.
- La versión mínima de Android se fija según el celular del usuario (ver pendientes).

## La versión web

- Llega después del MVP y se discute en su momento.
- Debe permitir leer libros guardados en la PC y ver la colección del celular.
- Leer carpetas de la PC desde una página web hoy funciona en Chrome y Edge, pero no en Firefox ni en Safari.
- Ver la colección del celular en la PC requiere que los datos pasen de un aparato al otro. Eso depende del tema de sincronización.
- Readium tiene una edición para web que podría servir para el lector.

## Alcance del MVP

| Área        | Entra en el MVP                                                     |
| ----------- | ------------------------------------------------------------------- |
| Aparato     | Celular Android                                                     |
| Tipo de app | Nativa, en Kotlin                                                   |
| Instalación | Directa en el celular del usuario                                   |
| Funciones   | Las definidas en el alcance del MVP de los dos documentos aprobados |

Llega después, sin descartarse:

| Plataforma                 | Cuándo          | Razón                                                          |
| -------------------------- | --------------- | -------------------------------------------------------------- |
| Web para la PC             | Después del MVP | Se discute más adelante; depende en parte de la sincronización |
| Publicación en Google Play | Después del MVP | Para uso personal basta instalarla directamente                |
| iOS                        | Sin fecha       | No planeado, no descartado                                     |

## Temas que quedan fuera de este documento

Cada uno se trata en una sesión aparte, según la regla de una sesión por tema:

- **Arquitectura interna:** cómo se organiza el código, dónde se guardan los datos y qué partes se podrían compartir con una futura web o con iOS (por ejemplo, con Kotlin Multiplatform).
- **Voces:** motor de voz, voces gratuitas y cuáles suenan más orgánicas.
- **Sincronización y respaldo:** necesaria para ver la colección del celular en la web.
- **Versión web:** sus funciones y cómo se construye.

## Pendientes y datos sin verificar

- Falta confirmar qué tan madura está la lectura en voz alta de Readium para Android, con resaltado de la frase y en segundo plano.
- Falta confirmar que Readium abre bien los EPUB de fans del usuario.
- Falta saber qué versión de Android tiene el celular del usuario para fijar la versión mínima.
- Falta comprobar cómo se detectan archivos nuevos en las carpetas elegidas sin gastar batería.
- Falta decidir si las tablets Android tendrán un diseño propio.
