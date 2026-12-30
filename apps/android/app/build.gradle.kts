// App: pantallas, navegación y unión de todas las piezas (ver docs/arquitectura.md).

plugins {
    id("raccoontail.android.application")
    id("raccoontail.android.compose")
    id("raccoontail.android.hilt")
    // Permite guardar la navegación al cerrar la app (las rutas se serializan).
    id("org.jetbrains.kotlin.plugin.serialization")
}

// Con -PcopiaDePrueba se instala como otra app, junto a la real y con su propia biblioteca.
val isTestCopy = providers.gradleProperty("copiaDePrueba").isPresent

android {
    namespace = "app.raccoontail"
    defaultConfig {
        applicationId = "app.raccoontail"
        versionCode = 2
        versionName = "0.2.0"
        manifestPlaceholders["appLabel"] = "@string/app_name"
    }
    buildTypes {
        debug {
            if (isTestCopy) {
                applicationIdSuffix = ".prueba"
                manifestPlaceholders["appLabel"] = "RaccoonTail prueba"
            }
        }
        // La copia sin depuración sirve para medir la fluidez: la de depuración es más lenta.
        // Lleva la misma clave que la otra, para instalar una encima sin perder su biblioteca.
        release {
            if (isTestCopy) {
                applicationIdSuffix = ".prueba"
                manifestPlaceholders["appLabel"] = "RaccoonTail prueba"
                signingConfig = signingConfigs.getByName("debug")
            }
        }
    }
    // Lo exige Readium, el lector de libros del módulo reader.
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    // Las pruebas con Robolectric leen los recursos de la app.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":reader"))
    implementation(project(":voice"))
    implementation(project(":importing"))
    implementation(project(":folders"))
    implementation(project(":data"))
    implementation(project(":design"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.compose.material3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.kotlinx.serialization.core)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // La pantalla vacía en la que las pruebas dibujan las piezas de Compose.
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(testFixtures(project(":data")))
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.robolectric)
}
