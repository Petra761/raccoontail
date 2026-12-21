// Voz: servicio de lectura en voz alta en segundo plano.

plugins {
    id("raccoontail.android.library")
}

android {
    namespace = "app.raccoontail.voice"
}

dependencies {
    implementation(project(":data"))
}
