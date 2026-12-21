// Carpetas: acceso a las carpetas elegidas, revisión y huella de cada archivo.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.folders"
}

dependencies {
    implementation(project(":data"))
}
