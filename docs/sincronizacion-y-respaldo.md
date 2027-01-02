# Sincronización y respaldo

Fecha de redacción: 20-12-2026

Documento de decisiones sobre cómo RaccoonTail protege los datos de la colección para no perderlos y cómo se prepara para que, más adelante, la web de la PC vea la colección del celular. Estado: aprobado por el usuario el 20-12-2026.

## Índice

- [Contexto](#contexto)
- [Decisiones](#decisiones)
- [Conceptos en lenguaje llano](#conceptos-en-lenguaje-llano)
- [Qué se quiere proteger](#qué-se-quiere-proteger)
- [Enfoques considerados](#enfoques-considerados)
- [Qué lleva el respaldo](#qué-lleva-el-respaldo)
- [Recuperar en un celular nuevo](#recuperar-en-un-celular-nuevo)
- [Importar sobre datos que ya existen](#importar-sobre-datos-que-ya-existen)
- [El mismo tomo en varios aparatos](#el-mismo-tomo-en-varios-aparatos)
- [Sincronización con la web](#sincronización-con-la-web)
- [Alcance del MVP](#alcance-del-mvp)
- [Temas que quedan fuera de este documento](#temas-que-quedan-fuera-de-este-documento)
- [Pendientes y datos sin verificar](#pendientes-y-datos-sin-verificar)

> **Construido el 29-12-2026** lo que entra en el MVP. Cómo quedó está en [Diseño del respaldo y la recuperación](./superpowers/specs/2026-12-29-respaldo-y-recuperacion-design.md), que cambia una cosa de este documento: el respaldo lleva también una miniatura de cada portada.

## Contexto

Este documento parte de las decisiones aprobadas en [Formatos de archivo](./formatos-de-archivo.md), [Biblioteca y estantes](./biblioteca-y-estantes.md), [Plataforma](./plataforma.md) y [Arquitectura](./arquitectura.md):

- La app es nativa de Android, en Kotlin, para uso personal, y funciona sin internet.
- Lee los libros desde las carpetas del usuario y nunca escribe en ellas.
- Los datos de la colección se guardan aparte, en la zona privada de la app: la base de datos Room, los ajustes en DataStore y las portadas como imágenes.
- Cada archivo tiene una **huella** (tamaño más un resumen de su contenido) que lo reconoce aunque se mueva o se renombre.
- El progreso se guarda **por archivo**.
- Más adelante habrá una web para la PC, que deberá mostrar la colección del celular y leer libros guardados en la PC.

**Cómo está hoy:** al desinstalar la app o perder el celular, la zona privada se borra y la colección se pierde entera. Los libros no se pierden por culpa de la app, porque viven en las carpetas del usuario.

Datos aportados por el usuario:

- No quiere pagar por servicios si se puede evitar.
- No es experto técnico, así que este documento explica cada concepto en lenguaje llano.

## Decisiones

1. Lo primero que se necesita es un **respaldo**. La **sincronización** llega con la web y no se descarta.
2. El respaldo protege **la lista de lo que el usuario tenía, el progreso de cada libro y la configuración de la app**. Los libros no se respaldan: si se pierden, el usuario los vuelve a descargar.
3. En un celular nuevo, el estante aparece como estaba. Los tomos cuyo archivo falta se ven como "archivo no encontrado": la app indica que el usuario lo tenía, pero no lo abre. Cuando el archivo vuelve a una carpeta vigilada, se enlaza y la lectura sigue donde quedó.
4. El MVP combina dos vías (enfoques A + B): un **archivo de respaldo que el usuario exporta e importa** y el **respaldo automático de Android**.
5. El respaldo en **Google Drive manejado por la app** (enfoque C) llega con la web y será la base de la sincronización.
6. Al importar un respaldo en un celular que ya tiene datos, la app **combina** los dos: no reemplaza. En cada archivo gana el progreso más reciente.
7. Nada de lo propuesto se descarta: el MVP solo define qué llega primero.

Decisiones tomadas por Claude a petición del usuario ("toma tú la decisión") o sin objeción suya. Las más pequeñas están marcadas como "decisión de Claude" en su sección:

1. Frecuencia: **un respaldo automático al día, más un botón "Respaldar ahora"**. En el peor caso se pierde el avance de un día. El botón sirve antes de cambiar de celular o de reinstalar la app. Estar al día al momento ya sería sincronizar.
2. En el MVP, "Respaldar ahora" es el **exportar del enfoque A**. El respaldo automático diario lo hace el **enfoque B**.

## Conceptos en lenguaje llano

| Término                            | Qué es                                                                                          | Por qué importa aquí                                                        |
| ---------------------------------- | ----------------------------------------------------------------------------------------------- | --------------------------------------------------------------------------- |
| Respaldo                           | Una copia guardada de los datos, para recuperarlos si se pierden                                | Es lo que protege la colección al perder o cambiar el celular               |
| Sincronización                     | Varios aparatos que se mantienen al día entre sí                                                | Es lo que necesitará la web para ver la colección del celular               |
| Respaldo automático de Android     | Función de Android que copia los datos de las apps a una carpeta oculta de Google Drive         | Es casi gratis de construir y no gasta el espacio de Drive                  |
| Carpeta privada de la app en Drive | Una carpeta de tu Google Drive que solo puede leer la app que la creó, invisible para ti        | Es donde la app guardaría su respaldo en el enfoque C                       |
| Huella                             | Tamaño del archivo más un resumen de su contenido, como una firma                               | Reconoce el mismo archivo en otro celular o en la PC, aunque cambie la ruta |
| Ruta                               | La dirección de un archivo dentro de las carpetas, por ejemplo `Libros/Makeine/m4k3ine001.epub` | Cambia de un aparato a otro, por eso no sirve para reconocer libros         |
| Combinar                           | Juntar dos versiones de los datos sin borrar ninguna, resolviendo las diferencias con una regla | Lo usa la importación del MVP y lo usará la sincronización                  |

## Qué se quiere proteger

En palabras del usuario, lo que más dolería perder:

| Qué                                                        | Por qué                                                                                   |
| ---------------------------------------------------------- | ----------------------------------------------------------------------------------------- |
| Qué títulos tenía                                          | Al cambiar de celular hay que volver a descargarlos, y lo difícil es recordar cuáles eran |
| El progreso en cada uno                                    | Quiere seguir donde lo dejó en cuanto vuelva a tener el archivo                           |
| La configuración: tipografía, colores, velocidad de la voz | Reconfigurar toda la app sería un dolor                                                   |

Los libros no hace falta protegerlos: el usuario los vuelve a descargar.

## Enfoques considerados

Opciones de dónde guardar el respaldo:

| Enfoque                                           | Cómo funciona                                                                                                                                                              | Costo                                        | Privacidad                                            | Sin internet                                             | Trabajo de construcción                                       | Resultado                                                                      |
| ------------------------------------------------- | -------------------------------------------------------------------------------------------------------------------------------------------------------------------------- | -------------------------------------------- | ----------------------------------------------------- | -------------------------------------------------------- | ------------------------------------------------------------- | ------------------------------------------------------------------------------ |
| A. Archivo que exporta el usuario                 | "Exportar respaldo" abre el "Guardar como" de Android y el usuario elige dónde dejarlo (PC, memoria, Google Drive). "Importar" lo recupera                                 | Gratis                                       | Total: el archivo es del usuario                      | Sí                                                       | Poco. Su formato sirve de base para las demás opciones        | **Elegido para el MVP**: es la vía garantizada                                 |
| B. Respaldo automático de Android                 | Android copia los datos de la app a una carpeta oculta de Google Drive, como mucho una vez al día, con el celular quieto y con wifi. Al instalar la app, los recupera solo | Gratis; no cuenta para el espacio de Drive   | Va a la cuenta de Google; el usuario no puede abrirlo | Espera a tener wifi                                      | Casi nada                                                     | **Elegido para el MVP**: cubre el día a día sin esfuerzo                       |
| C. Google Drive manejado por la app               | La app sube su respaldo a su carpeta privada en el Drive del usuario, con botón "Respaldar ahora" y respaldo diario                                                        | Gratis; usa los 15 GB gratuitos de la cuenta | Cuenta del usuario; solo la app lo lee                | Deja el respaldo en cola y lo sube al volver la conexión | Medio: proyecto en Google Cloud e inicio de sesión con Google | Llega con la web; base de la sincronización                                    |
| D. Carpeta sincronizada con otra herramienta      | La app deja el respaldo en una carpeta y otra herramienta (por ejemplo, Syncthing) la copia a la PC                                                                        | Gratis                                       | Total, sin nube                                       | Se copia cuando ambos aparatos coinciden en la red       | Poco para la app, pero depende de otra herramienta            | No elegido: la app de Syncthing para Android tiene mantenimiento irregular     |
| E. Servidor propio (por ejemplo, una API en .NET) | Un programa del usuario en internet guarda los datos                                                                                                                       | Alojamiento gratuito limitado, o de pago     | Total                                                 | No                                                       | Mucho                                                         | No elegido: cuesta dinero o mantenimiento y no resuelve nada que C no resuelva |

Lo que pesa en cada uno:

- **A** no depende de nada externo y su formato lo reutilizan C y la web. Necesita que el usuario se acuerde de exportar.
- **B** guarda como máximo 25 MB por app y conserva solo la copia más reciente. No se puede usar desde la web. La recuperación funciona también con apps instaladas sin Google Play: probado el 02-01-2027 con el almacén de pruebas de Android; falta verlo con una cuenta de Google (ver pendientes).
- **C**: para uso personal, Google no exige revisar la app si solo pide su carpeta privada en Drive, porque ese permiso es "no sensible". Mientras la configuración de Google esté en modo "pruebas", el permiso caduca a los 7 días, así que hay que pasarla a "producción".
- **D**: la app oficial de Syncthing para Android dejó de publicarse en diciembre de 2024. Sigue una versión comunitaria (Syncthing-Fork) cuyo mantenimiento ha sido irregular.
- **E** queda abierta por si la sincronización termina necesitando un servidor. [Arquitectura](./arquitectura.md) ya deja `apps/api/` reservada para ese caso.

Escribir el archivo exportado no rompe la regla de [Biblioteca y estantes](./biblioteca-y-estantes.md): la app nunca escribe en las carpetas de libros. Solo escribe el archivo que el usuario indica cada vez con "Guardar como".

## Qué lleva el respaldo

Propuesta de Claude, sin objeción del usuario.

| Entra                                                                                    | Razón                                                                                         |
| ---------------------------------------------------------------------------------------- | --------------------------------------------------------------------------------------------- |
| Series, tomos, títulos conocidos y autores                                               | Es la lista de lo que el usuario tenía                                                        |
| Estados de lectura, incluida la marca de "cambiado a mano"                               | Sin la marca, el cambio automático podría pisar lo que eligió el usuario                      |
| Los archivos de cada tomo, identificados por su **huella**, con su nombre real y formato | La huella reconoce el archivo en otro aparato aunque cambie la ruta; el nombre sirve de pista |
| El progreso de cada archivo, con su porcentaje de avance                                 | El porcentaje sirve cuando la posición exacta no coincide                                     |
| Marcadores                                                                               | Forman parte del progreso                                                                     |
| Ajustes: tipografía, tamaño, colores, tema, velocidad de la voz y demás                  | El usuario no quiere reconfigurar la app                                                      |
| Portadas elegidas a mano                                                                 | No se pueden recuperar solas                                                                  |
| Colecciones propias, cuando existan                                                      | Llegan después del MVP; el formato las prevé                                                  |

| No entra                                                      | Razón                                                                           |
| ------------------------------------------------------------- | ------------------------------------------------------------------------------- |
| Los libros                                                    | Decisión del usuario; además, la app no copia sus archivos                      |
| Portadas que se pueden sacar otra vez del EPUB o del catálogo | Se recuperan solas, y así el respaldo cabe en los 25 MB del enfoque B           |
| Respuestas guardadas del catálogo                             | Se vuelven a consultar                                                          |
| Lista de revisión pendiente                                   | Se vuelve a generar al revisar las carpetas                                     |
| Rutas y permisos de las carpetas                              | Android no los traspasa a otro celular; el usuario vuelve a elegir sus carpetas |

Decisiones de Claude sobre el formato:

- El archivo de respaldo es **un solo archivo** que contiene los datos en un formato de texto legible y las portadas elegidas a mano. Es un zip que se llama `raccoontail-` y la fecha.
- El archivo lleva un **número de versión del formato**, para que una app futura pueda leer respaldos viejos.
- Cada cosa se identifica con algo que **signifique lo mismo en cualquier aparato**, no con los números internos de la base de datos del celular: los archivos, por su huella; los tomos, por su serie y su número; las series, por su obra del catálogo o, si no tienen, por su título.
- Este formato es el **contrato común** que [Arquitectura](./arquitectura.md) dejaba para esta sesión: lo reutilizarán el enfoque C, la web y una posible API en .NET.

## Recuperar en un celular nuevo

```mermaid
flowchart TD
    A[Instalar la app en el celular nuevo] --> B{Hay respaldo automático de Android}
    B -->|Sí| C[Android recupera los datos al instalar]
    B -->|No| D[Importar el archivo de respaldo]
    C --> E[El estante aparece como estaba]
    D --> E
    E --> F[Los tomos sin archivo se ven como archivo no encontrado]
    F --> G[La app pide volver a elegir las carpetas de libros]
    G --> H[El usuario vuelve a descargar los libros que faltan]
    H --> I{La huella coincide}
    I -->|Sí| J[Se enlaza solo y sigue en la posición exacta]
    I -->|No| K[Lista de revisión: parece este tomo que ya tienes]
    K --> L[El usuario aprueba y sigue en el mismo porcentaje]
```

- "Continuar" en un tomo sin archivo no lo abre: avisa que el usuario lo tenía y que falta el archivo (decisión del usuario).
- **Archivo idéntico al original:** la huella coincide, se enlaza solo y la lectura sigue en la posición exacta.
- **Archivo distinto** (otra traducción u otra versión del mismo tomo): la huella no coincide. Entra en la lista de revisión con la propuesta "esto parece _Makeine_ tomo 1, que ya tienes en el estante". Al aprobarlo se une a ese tomo y la lectura sigue en el mismo porcentaje de avance, la misma regla que [Arquitectura](./arquitectura.md) fija para un archivo cambiado en su lugar. Propuesta de Claude.
- Si se recuperan las dos vías (el automático de Android y luego un archivo exportado), la segunda se combina con la primera según la regla de la sección siguiente.

## Importar sobre datos que ya existen

Decisión del usuario: importar **combina**, no reemplaza. Por ejemplo, si empezó a leer en el celular nuevo antes de importar el respaldo, no pierde lo hecho.

Antes de importar, la app muestra un resumen y pide confirmación, por ejemplo: "se agregan 12 tomos; en 2 se actualiza el progreso".

Reglas de combinación. La de progreso es del usuario; las demás son propuestas de Claude:

| Qué                      | Regla                                                                                                       |
| ------------------------ | ----------------------------------------------------------------------------------------------------------- |
| Series, tomos y archivos | Se juntan. Lo que coincide (misma huella, o misma serie y número de tomo) se une; lo demás se agrega        |
| Progreso de cada archivo | **Gana el más reciente**. Si las dos fechas son iguales, gana el más avanzado                               |
| Marcadores               | Se juntan todos; los repetidos se quedan una vez                                                            |
| Estados de lectura       | Gana el cambio más reciente                                                                                 |
| Portadas elegidas a mano | Gana la elegida más recientemente                                                                           |
| Ajustes                  | El resumen ofrece "usar los ajustes del respaldo", marcado por defecto                                      |
| Borrados                 | Combinar nunca borra nada. Lo que el usuario borró en un lado puede volver desde el otro, y se borra a mano |

"Gana el más reciente" y no "gana el más avanzado" para respetar las relecturas: si el usuario vuelve a empezar un tomo, el progreso nuevo es el que vale.

## El mismo tomo en varios aparatos

Un libro puede estar en el celular y en la PC con rutas distintas. Se reconoce así:

| Caso                                                               | Qué pasa                                                                                                                                        |
| ------------------------------------------------------------------ | ----------------------------------------------------------------------------------------------------------------------------------------------- |
| Mismo archivo (misma huella), rutas distintas                      | Es el mismo archivo: comparte progreso y marcadores                                                                                             |
| Archivo distinto del mismo tomo (otra versión, idioma o formato)   | Se une al tomo mediante la revisión. Tiene su propio progreso, porque el progreso es por archivo, y el tomo muestra el del último archivo leído |
| Mismo tomo leído en dos aparatos sin conexión, que luego se juntan | Gana el progreso más reciente de cada archivo, con la misma regla que la importación                                                            |

Consecuencia para la web: la huella tiene que calcularse **exactamente igual** en el celular y en la PC. El método es fijo y está en [Arquitectura](./arquitectura.md#huella).

## Sincronización con la web

Llega con la versión web y no se diseña aquí. Lo que queda decidido o previsto:

- El canal será el **enfoque C**: la app guarda la colección en su carpeta privada del Google Drive del usuario, y la web la lee desde allí.
- Se reutilizan el **formato del respaldo** y las **reglas de combinación** de este documento.
- La web podrá leer libros guardados en la PC. Si un libro de la PC tiene la misma huella que uno del celular, comparten progreso.
- Si el enfoque C se queda corto, por ejemplo para cambios casi al momento, el enfoque E (servidor propio, quizá en .NET) queda abierto.

```mermaid
flowchart LR
    A[MVP: archivo exportado y respaldo automático de Android] --> B[Con la web: Google Drive manejado por la app]
    B --> C[Sincronización entre celular y PC]
    C -.-> D[Si hace falta: servidor propio]
```

## Alcance del MVP

| Área                | Entra en el MVP                                                                                                                                   |
| ------------------- | ------------------------------------------------------------------------------------------------------------------------------------------------- |
| Exportar            | "Respaldar ahora" en Ajustes: guarda el archivo de respaldo donde el usuario elija con "Guardar como"                                             |
| Importar            | Elegir un archivo de respaldo, ver el resumen, confirmar y combinar                                                                               |
| Respaldo automático | Respaldo automático de Android activado, limitado a los datos de la lista "Entra", para no pasar de 25 MB                                         |
| Recuperación        | Estante completo con "archivo no encontrado", aviso al tocar "Continuar", pedido de volver a elegir carpetas y reenlace por huella o por revisión |
| Contenido           | Colección, estados, archivos con su huella, progreso, marcadores, ajustes y portadas elegidas a mano                                              |

Llega después, sin descartarse:

| Función                                      | Cuándo                   | Razón                                                 |
| -------------------------------------------- | ------------------------ | ----------------------------------------------------- |
| Google Drive manejado por la app (enfoque C) | Con la web               | Es el canal para que la web vea la colección          |
| Sincronización entre celular y PC            | Con la web               | Necesita la web                                       |
| Carpeta sincronizada (enfoque D)             | Sin fecha                | Depende de una herramienta externa de futuro incierto |
| Servidor propio (enfoque E)                  | Solo si C se queda corto | Costo y mantenimiento                                 |

## Temas que quedan fuera de este documento

Cada uno se trata en una sesión aparte, según la regla de una sesión por tema:

- **Versión web:** sus funciones, su diseño y cómo se construye, incluido cómo se ve la colección en la PC.
- **Organización interna del código:** dónde vive en la app la lógica de respaldo. Ya hay un marco en [Arquitectura](./arquitectura.md).
- **Voces:** motor de voz y voces gratuitas.

## Pendientes y datos sin verificar

- El respaldo automático se probó el 02-01-2027 en un celular con Android 14, con una copia de la app instalada con `adb install`. Al desinstalarla y reinstalarla, Android devolvió los datos durante la instalación y el estante volvió al abrirla: 185 tomos de 63 series, con su avance, marcadores, portadas y ajustes, idénticos a los de antes. Se usó el almacén de pruebas de Android, que guarda la copia en el propio celular. Falta verlo con una cuenta de Google, que es por donde pasará la copia real.
- El enfoque B no hace nada si la copia de seguridad del celular está apagada, y puede estarlo sin que el usuario lo sepa: lo estaba en el celular de la prueba. La pantalla Respaldo dice que depende de ella, pero no si está encendida.
- Sumar un respaldo a una biblioteca con libros se probó ese mismo día en el mismo celular: los 183 tomos de la copia de prueba sobre una biblioteca inventada de 7, con 5 en común. Quedaron los 185 distintos, con el avance más reciente de cada archivo, los marcadores de las dos, la serie favorita y la portada elegida a mano. Sumarlo otra vez no cambió nada.
- Las condiciones exactas del respaldo automático (quieto, con wifi, cargando, cada cuánto) varían según la fuente y el fabricante del celular. Hay que observarlo en el celular real.
- El tamaño se midió en la PC el 02-01-2027, con bibliotecas simuladas de 100 a 3000 tomos: el respaldo automático nunca pasó de 21,2 MB. Las cifras están en [Diseño del respaldo y la recuperación](./superpowers/specs/2026-12-29-respaldo-y-recuperacion-design.md#miniaturas-de-las-portadas).
- Falta confirmar, para el enfoque C, que una web del mismo proyecto de Google Cloud puede leer la carpeta privada que creó la app de Android. No se verificó.
- En un foro de Google hay una pregunta sin respuesta oficial sobre si usar la carpeta privada de Drive para respaldo y sincronización requiere un permiso especial según las condiciones de uso. Hay que revisarlo antes de construir el enfoque C.
- La regla "gana el más reciente" depende de que la hora de los dos aparatos sea correcta. Una fecha del futuro cuenta como el momento de sumar el respaldo; un reloj atrasado no se puede detectar.
- Falta decidir, para la sincronización, cómo se propaga un borrado de un aparato a otro. En la importación del MVP, combinar nunca borra.
- No se investigaron los alojamientos gratuitos para el enfoque E, porque no entra en el plan.
- El mantenimiento de Syncthing-Fork en 2026 solo se confirmó con una fuente secundaria.

Fuentes consultadas el 20-12-2026:

- [Respaldo automático de Android (Auto Backup)](https://developer.android.com/identity/data/autobackup)
- [Resumen del respaldo de datos en Android](https://developer.android.com/google/backup)
- [Probar el respaldo y la recuperación en Android](https://developer.android.com/identity/data/testingbackup)
- [Permisos de la API de Google Drive](https://developers.google.com/workspace/drive/api/guides/api-specific-auth)
- [Carpeta privada de una app en Google Drive](https://developers.google.com/workspace/drive/api/guides/appdata)
- [Público de la app y caducidad de 7 días en modo pruebas](https://support.google.com/cloud/answer/15549945)
- [Apps sin verificar en Google Cloud](https://support.google.com/cloud/answer/7454865)
- [Pregunta en el foro de Google sobre Drive para respaldo](https://discuss.google.dev/t/request-for-official-contact-google-drive-api-express-prior-written-consent-for-backup-use-case/408879)
- [Fin de la app de Syncthing para Android](https://forum.syncthing.net/t/discontinuing-syncthing-android/23002)
- [Syncthing-Fork en F-Droid](https://f-droid.org/en/packages/com.github.catfriend1.syncthingfork)
