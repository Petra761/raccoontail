// Datos: base de datos Room, ajustes en DataStore, portadas guardadas y apertura de
// los EPUB, que comparten el lector y la voz.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.data"
    compileOptions {
        isCoreLibraryDesugaringEnabled = true
    }
    testOptions {
        unitTests.isIncludeAndroidResources = true
    }
    // El EPUB de prueba, que también usan las pruebas de reader y voice.
    testFixtures {
        enable = true
    }
}

dependencies {
    implementation(project(":core-domain"))

    // api: el constructor del repositorio usa DataStore, así que quien use este
    // módulo también necesita conocer ese tipo.
    api(libs.androidx.datastore.preferences)
    // api: abrir un libro devuelve un tipo de Readium.
    api(libs.readium.shared)
    implementation(libs.readium.streamer)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}
