// Aspecto de la app: tema, letras y piezas de libro. Lo usan app y reader.

plugins {
    id("raccoontail.android.library")
    id("raccoontail.android.compose")
}

android {
    namespace = "app.raccoontail.design"
    // Las pruebas con Robolectric leen los recursos de la app.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    // api: los colores de una obra se calculan allí.
    api(project(":core-domain"))

    implementation(libs.androidx.compose.material3)

    // La pantalla vacía en la que las pruebas dibujan las piezas de Compose.
    debugImplementation(libs.androidx.compose.ui.test.manifest)

    testImplementation(libs.junit)
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.robolectric)
}
