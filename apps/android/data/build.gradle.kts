// Datos: base de datos Room, ajustes en DataStore y portadas guardadas.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.data"
}

dependencies {
    implementation(project(":core-domain"))

    // api: el constructor del repositorio usa DataStore, así que quien use este
    // módulo también necesita conocer ese tipo.
    api(libs.androidx.datastore.preferences)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}
