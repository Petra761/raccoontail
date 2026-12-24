// Núcleo: modelos de la colección y sus reglas, en Kotlin puro.

plugins {
    id("raccoontail.jvm.library")
    // Las obras de los catálogos se guardan escritas en JSON.
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    // api: quien use CatalogWork necesita saber convertirlo.
    api(libs.kotlinx.serialization.core)

    testImplementation(libs.junit)
}
