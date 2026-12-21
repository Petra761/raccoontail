// Activa Jetpack Compose en un módulo de Android que ya aplicó
// raccoontail.android.application o raccoontail.android.library.

import com.android.build.api.dsl.CommonExtension

plugins {
    id("org.jetbrains.kotlin.plugin.compose")
}

// Espera a que el plugin de Android esté aplicado, sea cual sea el orden.
pluginManager.withPlugin("com.android.base") {
    extensions.configure<CommonExtension> {
        buildFeatures.compose = true
    }
}

val libs = extensions.getByType<VersionCatalogsExtension>().named("libs")

dependencies {
    // El BOM fija juntas las versiones de todas las piezas de Compose.
    val composeBom = platform(libs.findLibrary("androidx-compose-bom").get())
    "implementation"(composeBom)
    "implementation"(libs.findLibrary("androidx-compose-ui").get())
    "implementation"(libs.findLibrary("androidx-compose-ui-tooling-preview").get())
    // Herramientas de vista previa: solo en la versión de depuración.
    "debugImplementation"(libs.findLibrary("androidx-compose-ui-tooling").get())
}
