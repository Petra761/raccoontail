// Importación: convierte archivos nuevos en propuestas y ejecuta la cola de consultas.

plugins {
    id("raccoontail.android.library")
    id("raccoontail.android.hilt")
}

android {
    namespace = "app.raccoontail.importing"
    // Lo pide el módulo data, por Readium.
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":folders"))
    implementation(project(":core-catalog"))
    implementation(project(":data"))
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(testFixtures(project(":data")))
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}
