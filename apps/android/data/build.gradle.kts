// Datos: base de datos Room, ajustes en DataStore, portadas guardadas y apertura de
// los EPUB, que comparten el lector y la voz.

plugins {
    id("raccoontail.android.library")
    id("raccoontail.android.hilt")
    id("androidx.room")
    id("org.jetbrains.kotlin.plugin.serialization")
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
    // La prueba de migración lee de aquí cómo eran las tablas en cada versión.
    sourceSets.getByName("test").assets.directories.add("$projectDir/schemas")
}

room {
    // Guarda cómo son las tablas en cada versión, para probar que al actualizar la app
    // no se pierden datos. Estos archivos se suben a git.
    schemaDirectory("$projectDir/schemas")
}

dependencies {
    // api: los repositorios devuelven los modelos del núcleo.
    api(project(":core-domain"))

    // api: el constructor del repositorio usa DataStore, así que quien use este
    // módulo también necesita conocer ese tipo.
    api(libs.androidx.datastore.preferences)
    // api: abrir un libro devuelve un tipo de Readium.
    api(libs.readium.shared)
    implementation(libs.readium.streamer)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.palette)
    // Las obras de los catálogos se guardan como JSON.
    implementation(libs.kotlinx.serialization.json)
    ksp(libs.androidx.room.compiler)
    coreLibraryDesugaring(libs.desugar.jdk.libs)

    // api: la base de datos de prueba es un tipo de Room.
    testFixturesApi(libs.androidx.room.runtime)
    testFixturesImplementation(libs.kotlinx.coroutines.test)

    testImplementation(libs.androidx.room.testing)
    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
    testImplementation(libs.robolectric)
}
