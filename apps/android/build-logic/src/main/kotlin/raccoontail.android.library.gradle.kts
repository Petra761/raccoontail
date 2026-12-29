// Módulo de biblioteca de Android (data, design, folders, importing, reader, voice).
// AGP 9 ya trae Kotlin incluido: no hace falta el plugin kotlin-android.

plugins {
    id("com.android.library")
    id("raccoontail.kotlin.style")
}

android {
    compileSdk {
        version =
            release(AndroidSdk.COMPILE) {
                minorApiLevel = AndroidSdk.COMPILE_MINOR
            }
    }
    defaultConfig {
        minSdk = AndroidSdk.MIN
    }
    lint {
        targetSdk = AndroidSdk.TARGET
        warningsAsErrors = true
    }
}

kotlin {
    jvmToolchain(JAVA_VERSION)
}
