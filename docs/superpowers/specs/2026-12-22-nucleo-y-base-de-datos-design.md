# Diseño del núcleo y la base de datos

Fecha de redacción: 22-12-2026

Diseño de la sesión 4 (issue 4): los modelos de la colección, sus reglas y su almacenamiento. Estado: aprobado por el usuario el 22-12-2026. Parte de [Arquitectura](../../arquitectura.md), [Biblioteca y estantes](../../biblioteca-y-estantes.md) e [Interfaz y navegación](../../interfaz-y-navegacion.md).

## Índice

- [Objetivo](#objetivo)
- [Enfoques](#enfoques)
- [Núcleo](#núcleo)
- [Base de datos](#base-de-datos)
- [Posición de lectura](#posición-de-lectura)
- [Pruebas](#pruebas)
- [Fuera de alcance](#fuera-de-alcance)

## Objetivo

Que las sesiones 5 a 8 (carpetas, importación, catálogos y estante) trabajen sobre una base ya probada, y que la posición de lectura viva en ella y sobreviva a cerrar la app y a reiniciar el celular. Ninguna pantalla cambia.

## Enfoques

El progreso pertenece a un archivo, y el diagrama exigía que todo archivo tuviera carpeta vigilada y huella. Los libros abiertos hoy con "Abrir EPUB" no tienen ninguna de las dos: llegan en la sesión 5.

| Enfoque                         | A cambio de                                                  | Resultado                    |
| ------------------------------- | ------------------------------------------------------------ | ---------------------------- |
| A. Carpeta y huella opcionales  | Dos columnas del diagrama admiten vacío                      | **Elegido** (por el usuario) |
| B. Carpeta ficticia "sueltos"   | Un dato falso que las demás partes deben saber ignorar       | Descartado                   |
| C. Dejar esos libros en ajustes | Incumple el issue: la posición no pasaría a la base de datos | Descartado                   |

Con A, la sesión 5 calcula la huella que falta y une el archivo suelto con el de la carpeta, sin perder el progreso.

## Núcleo

Modelos en Kotlin puro (`core-domain`) y tres reglas:

- **El estado automático solo avanza:** de pendiente a leyendo y de leyendo a terminado, nunca al revés.
- **Tomo siguiente:** el de número inmediatamente mayor que el usuario tiene.
- **Continúa leyendo:** qué series aparecen y con qué tomo, según [Arquitectura](../../arquitectura.md).

**Libros sin serie:** ya estaba decidido que cada uno es una serie de un solo tomo. Se distingue de una serie de la que solo se tiene el tomo 1 en que su tomo **no lleva número**.

## Base de datos

- Room 2.8.5, la versión estable. Room 3 sigue en versión de prueba.
- Todas las tablas del diagrama, salvo las marcadas "Después del MVP".
- Solo se escriben las consultas de colección y progreso. Cada sesión añade las suyas.
- El esquema de cada versión se guarda en el repositorio, para probar las migraciones futuras.
- Las piezas se conectan con Hilt, como estaba previsto, en lugar de crearse a mano.

## Posición de lectura

- El lector y la voz la guardan en `reading_progress`. Una columna nueva conserva "Volver a donde estabas".
- "Seguir leyendo" ofrece el libro con el progreso más reciente. Mientras suena la voz, es el de la voz.
- Lo guardado por la versión 0.1.0 se copia una sola vez y luego se borra de su sitio anterior.
- Si una posición no trae el avance total, se conserva el último conocido.
- La velocidad de la voz sigue en DataStore. Los demás ajustes llegan con sus pantallas.

## Pruebas

- En la PC y en CI: reglas del núcleo, consultas de la base de datos, copia de los datos de la versión 0.1.0 y cierre y reapertura de la base.
- Se mantienen JUnit y Robolectric, que ya usa el proyecto. No hacen falta simulacros (_mocks_), capturas de pantalla ni medición de cobertura para esta sesión.
- A mano, en el celular: actualizar sobre la versión instalada, cerrar la app y reiniciar; el libro abre en su página.

## Fuera de alcance

Carpetas, huella, importación y pantallas de biblioteca. El conteo de 2 minutos de lectura activa va con los estados automáticos, en la sesión 8; aquí solo existe su columna.
