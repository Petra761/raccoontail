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

    implementation(libs.androidx.work.runtime)
    implementation(libs.androidx.hilt.work)
    ksp(libs.androidx.hilt.compiler)
    implementation(libs.ktor.client.okhttp)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(testFixtures(project(":data")))
    testImplementation(libs.androidx.work.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.ktor.client.mock)
    testImplementation(libs.robolectric)
}
