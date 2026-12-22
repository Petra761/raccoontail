# Plan de la lectura en voz alta

Fecha de redacción: 22-12-2026

**Objetivo:** escuchar un EPUB en segundo plano, con controles en el lector y en la notificación.

**Diseño:** [Diseño de la lectura en voz alta](../specs/2026-12-22-lectura-en-voz-alta-design.md)

**Ejecución:** en la misma sesión, tarea por tarea. Los commits se proponen al usuario en lista, sin firma del asistente.

## Reglas comunes

- Versiones solo en `libs.versions.toml`: Media3 1.11.2 y los módulos de voz de Readium 3.4.0.
- Código en inglés, comentarios y textos en español, textos en recursos.
- `./gradlew spotlessApply` tras editar y `./gradlew build` en verde al final.

## Casos que hay que cuidar

1. Llega una llamada: pausa, y sigue al colgar solo si estaba sonando.
2. Se cierra el lector o se quita la app de recientes: la voz sigue y la posición se guarda.
3. Se detiene la voz tras hojear: la posición guardada es la de la página visible.
4. Se escucha un segundo libro: el primero conserva su posición.
5. Un enlace, una nota o el índice mientras suena: la voz no se mueve.

## Tareas

### 1. Piezas compartidas (`data`)

- [x] Mover `BookOpener` y `TableOfContents` con sus pruebas a `app.raccoontail.data.book`, públicos.
- [x] `VoiceContract`: orden de abrir y datos que publica el servicio.
- [x] `VoiceSettingsRepository`: `speed: Flow<Float>`, `saveSpeed(Float)`, `bookUri(): String?`, `saveBookUri(String)`; `nextVoiceSpeed(current: Float): Float`.

### 2. Servicio (`voice`)

- [x] `VoicePlayer`: `SimpleBasePlayer` sobre el navegador de Readium, con frase anterior y siguiente, velocidad y capítulo.
- [x] `VoiceAudioFocus`: pausa en interrupciones y sigue al terminar.
- [x] `VoiceService`: abre el libro, notificación, posición cada pocos segundos y celular despierto mientras suena.

### 3. Lector (`reader`)

- [x] `VoiceControl`: estado de la voz como `StateFlow<VoiceState>` y órdenes.
- [x] `ReaderViewModel`: seguir u hojear, y qué posición se guarda. Pruebas de los casos 3, 4 y 5.
- [x] Barra de voz, botones al hojear, resaltado y diálogo de voz no disponible.

### 4. Entrada (`app`)

- [x] Servicio para el lector y abrirlo desde la notificación.

### 5. Tartamudeo

- [x] Audios de comparación con la voz de Google en `tmp/`. Decisión del usuario: sin regla por ahora.

### 6. Cierre

- [x] Revisión con `android-permissions-security` y `android-intent-security`, `./gradlew build`, prueba en el celular, documentos y `CHANGELOG.md`.
