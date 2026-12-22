// Activa Hilt en un módulo de Android: entrega a cada pieza lo que necesita.
// KSP lee las anotaciones (@Inject, @Module...) y escribe el código que las une.

plugins {
    id("com.google.devtools.ksp")
    id("com.google.dagger.hilt.android")
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    "implementation"(libs.findLibrary("hilt-android").get())
    "ksp"(libs.findLibrary("hilt-compiler").get())
    // Para que Hilt entienda el código compilado con la versión de Kotlin del proyecto.
    "ksp"(libs.findLibrary("kotlin-metadata-jvm").get())
}
