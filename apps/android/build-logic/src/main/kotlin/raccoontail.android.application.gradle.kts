// Módulo de la app instalable (app): une todos los demás módulos.

plugins {
    id("com.android.application")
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
        targetSdk = AndroidSdk.TARGET
    }
    lint {
        warningsAsErrors = true
    }
}

kotlin {
    jvmToolchain(JAVA_VERSION)
}
