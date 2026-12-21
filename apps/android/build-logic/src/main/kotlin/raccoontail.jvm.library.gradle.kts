// Módulo de Kotlin puro (core-domain, core-catalog): no puede usar nada de
// Android, para que algún día pueda compartirse con la web o con iOS.

plugins {
    id("org.jetbrains.kotlin.jvm")
    // Android Lint también revisa módulos sin Android.
    id("com.android.lint")
    id("raccoontail.kotlin.style")
}

kotlin {
    jvmToolchain(JAVA_VERSION)
}

lint {
    warningsAsErrors = true
}
