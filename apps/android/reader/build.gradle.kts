// Lector: muestra el libro con Readium y guarda posición y marcadores.

plugins {
    id("raccoontail.android.library")
    id("raccoontail.android.compose")
    id("raccoontail.android.hilt")
}

android {
    namespace = "app.raccoontail.reader"
    // Readium pide activarlo en todos los módulos que lo usan.
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    // Las pruebas con Robolectric leen los recursos de la app.
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":data"))
    implementation(project(":design"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.fragment.ktx)
    implementation(libs.androidx.hilt.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.compose.material3)
    implementation(libs.media3.session)
    // VoiceControl usa sus posiciones: quien maneje la voz también las necesita.
    api(libs.readium.shared)
    implementation(libs.readium.navigator)
    implementation(libs.androidx.webkit)
    implementation(libs.jsoup)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    debugImplementation(libs.androidx.compose.ui.test.manifest)
    testImplementation(testFixtures(project(":data")))
    testImplementation(libs.androidx.compose.ui.test.junit4)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}
