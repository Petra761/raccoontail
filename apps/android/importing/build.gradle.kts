// Importación: convierte archivos nuevos en propuestas y ejecuta la cola de consultas.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.importing"
}

dependencies {
    implementation(project(":folders"))
    implementation(project(":core-catalog"))
    implementation(project(":data"))
}
