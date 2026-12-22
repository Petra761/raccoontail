// Formato del código Kotlin con ktlint, a través de Spotless.
//   ./gradlew spotlessCheck   revisa el formato (lo usa el CI)
//   ./gradlew spotlessApply   lo corrige
// Las reglas de estilo están en el .editorconfig de la raíz del repositorio.

plugins {
    id("com.diffplug.spotless")
}

val ktlintVersion =
    extensions
        .getByType<VersionCatalogsExtension>()
        .named("libs")
        .findVersion("ktlint")
        .get()
        .requiredVersion

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("*.gradle.kts")
        ktlint(ktlintVersion)
    }
}
