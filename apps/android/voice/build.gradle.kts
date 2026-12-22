// Voz: servicio de lectura en voz alta en segundo plano.

plugins {
    id("raccoontail.android.library")
    id("raccoontail.android.hilt")
}

android {
    namespace = "app.raccoontail.voice"
    // Obligatorio para usar Readium.
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
}

dependencies {
    implementation(project(":data"))

    implementation(libs.androidx.core.ktx)
    implementation(libs.media3.session)
    implementation(libs.readium.navigator.media.tts)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(testFixtures(project(":data")))
    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
}
