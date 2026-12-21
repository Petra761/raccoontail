// Datos: base de datos Room, ajustes en DataStore y portadas guardadas.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.data"
}

dependencies {
    implementation(project(":core-domain"))
}
