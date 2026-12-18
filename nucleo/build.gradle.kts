// Regras do app sem nada de Android (CR, notas, faltas, matrícula, curso, leitores de PDF já em texto).
// Usado pelo app do celular e pelo app de PC.
plugins {
    alias(libs.plugins.kotlin.jvm)
}

kotlin { jvmToolchain(17) }

dependencies {
    testImplementation(libs.junit)
}

tasks.withType<Test>().configureEach {
    testLogging { events("passed", "failed", "skipped") }
}
