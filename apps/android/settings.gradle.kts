// Configuración del proyecto de Android de RaccoonTail: de dónde salen las
// dependencias y qué módulos forman la app (ver docs/arquitectura.md).

pluginManagement {
    // Los plugins de convención propios viven en build-logic/.
    includeBuild("build-logic")
    repositories {
        google {
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        mavenCentral()
        gradlePluginPortal()
    }
}

dependencyResolutionManagement {
    // Ningún módulo puede declarar repositorios por su cuenta: todos usan estos.
    repositoriesMode = RepositoriesMode.FAIL_ON_PROJECT_REPOS
    repositories {
        google {
            content {
                includeGroupByRegex("androidx.*")
                includeGroupByRegex("com\\.android.*")
                includeGroupByRegex("com\\.google.*")
            }
        }
        mavenCentral()
    }
}

plugins {
    // Descarga el JDK 17 si la máquina no lo tiene.
    id("org.gradle.toolchains.foojay-resolver-convention") version "1.0.0"
}

rootProject.name = "RaccoonTail"

// Núcleo en Kotlin puro, sin nada de Android.
include(":core-domain")
include(":core-catalog")

// Módulos de Android.
include(":data")
include(":design")
include(":folders")
include(":importing")
include(":reader")
include(":voice")
include(":app")
