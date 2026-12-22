// Los archivos src/main/kotlin/*.gradle.kts se convierten en plugins con el
// mismo nombre (por ejemplo, raccoontail.android.library).

plugins {
    `kotlin-dsl`
    // Formato de build-logic. Se ejecuta con ./gradlew spotlessCheck desde la
    // raíz. Spotless no revisa archivos de fuera de esta carpeta, así que
    // settings.gradle.kts y build.gradle.kts de la raíz quedan sin revisar.
    alias(libs.plugins.spotless)
}

dependencies {
    // Plugins que los de convención aplican por dentro.
    implementation(libs.android.gradlePlugin)
    implementation(libs.kotlin.gradlePlugin)
    implementation(libs.kotlin.composeGradlePlugin)
    implementation(libs.kotlin.serializationGradlePlugin)
    implementation(libs.ksp.gradlePlugin)
    implementation(libs.hilt.gradlePlugin)
    implementation(libs.androidx.room.gradlePlugin)
    implementation(libs.spotless.gradlePlugin)
}

val ktlintVersion = libs.versions.ktlint.get()

spotless {
    kotlin {
        target("src/**/*.kt")
        ktlint(ktlintVersion)
    }
    kotlinGradle {
        target("*.gradle.kts", "src/**/*.gradle.kts")
        ktlint(ktlintVersion)
    }
}

// Con build, check también revisa el formato de este proyecto.
tasks.named("check") {
    dependsOn("spotlessCheck")
}
