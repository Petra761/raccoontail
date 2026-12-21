// Lector: muestra el libro con Readium y guarda posición y marcadores.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.reader"
}

dependencies {
    implementation(project(":data"))
}
