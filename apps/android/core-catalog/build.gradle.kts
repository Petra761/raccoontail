// Catálogos: consultas a AniList, MangaUpdates y Open Library, en Kotlin puro.

plugins {
    id("raccoontail.jvm.library")
    // Convierte las respuestas, que llegan en JSON.
    id("org.jetbrains.kotlin.plugin.serialization")
}

dependencies {
    // api: los catálogos devuelven obras del núcleo.
    api(project(":core-domain"))
    // api: quien los crea elige cómo se conectan.
    api(libs.ktor.client.core)
    implementation(libs.kotlinx.serialization.json)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
}
