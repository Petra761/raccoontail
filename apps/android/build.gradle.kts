// Proyecto raíz: no tiene código. Engancha a sus tareas de formato las de
// build-logic/, que es una compilación aparte con sus propios scripts.

plugins {
    // Carga aquí, sin aplicarlos, los plugins de build-logic (AGP, Kotlin,
    // Spotless...), para que todos los módulos compartan una sola copia.
    id("raccoontail.kotlin.style") apply false
}

tasks.register("spotlessCheck") {
    group = "verification"
    description = "Revisa el formato de build-logic/."
    dependsOn(gradle.includedBuild("build-logic").task(":spotlessCheck"))
}

tasks.register("spotlessApply") {
    group = "formatting"
    description = "Da formato a build-logic/."
    dependsOn(gradle.includedBuild("build-logic").task(":spotlessApply"))
}

tasks.register("check") {
    group = "verification"
    description = "Revisa el formato de build-logic/."
    dependsOn("spotlessCheck")
}

tasks.register("build") {
    group = "build"
    description = "Compila build-logic/ y revisa su formato."
    dependsOn("check")
}
