import org.jetbrains.compose.desktop.application.dsl.TargetFormat

// App de PC (Windows). Usa as regras de :nucleo e o MESMO banco do celular (entidades e DAOs compilados daqui,
// sem tocar no app Android), então o arquivo de backup do celular abre direto no PC.
plugins {
    alias(libs.plugins.kotlin.jvm)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
    alias(libs.plugins.ksp)
}

kotlin { jvmToolchain(17) }

// Entidades e DAOs do app (Kotlin puro + Room). Arquivo novo com @Entity/@Dao no app: acrescentar aqui.
val dadosDoApp = listOf("Entidades.kt", "Daos.kt", "Conversores.kt", "Categorias.kt", "Extras.kt", "Frequencia.kt", "Historico.kt", "Oferta.kt", "Professores.kt", "PlanoEnsino.kt", "PlanoHistorico.kt", "DriveApi.kt")
// Copia só esses arquivos (o KSP ignora filtros de include e pegaria os arquivos Android da pasta).
val copiarDados by tasks.registering(Sync::class) {
    from(rootDir.resolve("app/src/main/java/br/ufes/appufes/data")) { dadosDoApp.forEach { include(it) } }
    into(layout.buildDirectory.dir("dadosDoApp/br/ufes/appufes/data"))
}
sourceSets.main { kotlin.srcDir(files(layout.buildDirectory.dir("dadosDoApp")).builtBy(copiarDados)) }

// Esquemas de cada versão do banco do celular, com o nome do banco do PC: o Room gera deles as conversões de cópias antigas.
val esquemasDoBanco = layout.buildDirectory.dir("esquemas")
val copiarEsquemas by tasks.registering(Sync::class) {
    from(rootDir.resolve("app/schemas/br.ufes.appufes.data.BancoApp")) { into("br.ufes.appufes.desktop.BancoPc") }
    into(esquemasDoBanco)
}
ksp { arg("room.schemaLocation", esquemasDoBanco.get().asFile.path) }
tasks.matching { it.name == "kspKotlin" }.configureEach { inputs.files(copiarEsquemas).withPropertyName("esquemasDoBanco") }

// Visual compartilhado com o celular (Compose puro): paleta/tipografia/formas e os componentes básicos. Mesmo arquivo, mesma cara.
val copiarVisual by tasks.registering(Sync::class) {
    val ui = rootDir.resolve("app/src/main/java/br/ufes/appufes/ui")
    from(ui.resolve("theme")) { include("Paleta.kt"); into("theme") }
    from(ui.resolve("telas")) { include("Kit.kt", "Etiqueta.kt", "AnelMedia.kt", "AvisoImportacao.kt", "Formatos.kt", "Frequencia.kt", "Icones.kt", "Calendario.kt", "Inicio.kt", "TelaFaltas.kt", "Planejar.kt", "CargaHoraria.kt", "Atividades.kt", "Simular.kt", "Desempenho.kt", "TelaProfessores.kt", "ProfessoresPdf.kt", "TelaComVoltar.kt", "Categorias.kt", "TelaDisciplina.kt", "DadosWidgets.kt"); into("telas") }
    into(layout.buildDirectory.dir("visualDoApp/br/ufes/appufes/ui"))
}
sourceSets.main { kotlin.srcDir(files(layout.buildDirectory.dir("visualDoApp")).builtBy(copiarVisual)) }

// Mostra o motivo no log do CI quando um teste falha.
tasks.withType<Test>().configureEach { testLogging.exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL }

// Fontes (Manrope e Inter): as mesmas do celular.
val copiarFontes by tasks.registering(Sync::class) {
    from(rootDir.resolve("app/src/main/res/font")) { into("font") }
    into(layout.buildDirectory.dir("fontesDoApp"))
}
sourceSets.main { resources.srcDir(files(layout.buildDirectory.dir("fontesDoApp")).builtBy(copiarFontes)) }

// Cliente OAuth "App para computador" (login Google para o Drive): vem de variáveis de ambiente, fora do código.
val configGoogle by tasks.registering {
    val saida = layout.buildDirectory.dir("google")
    val id = System.getenv("GOOGLE_PC_ID").orEmpty()
    val chave = System.getenv("GOOGLE_PC_CHAVE").orEmpty()
    inputs.property("id", id); inputs.property("chave", chave)
    outputs.dir(saida)
    doLast { saida.get().file("google.properties").asFile.apply { parentFile.mkdirs() }.writeText("id=$id\nchave=$chave\n") }
}
sourceSets.main { resources.srcDir(files(layout.buildDirectory.dir("google")).builtBy(configGoogle)) }
tasks.matching { it.name == "kspKotlin" || it.name == "compileKotlin" }.configureEach { dependsOn(copiarDados, copiarVisual) }

dependencies {
    implementation(project(":nucleo"))
    implementation(compose.desktop.currentOs)
    implementation(compose.material3)
    implementation(compose.materialIconsExtended)
    implementation(libs.room.runtime)
    implementation(libs.sqlite.bundled)
    implementation(libs.kotlinx.coroutines.swing)
    implementation(libs.org.json)
    implementation(libs.pdfbox.pc)
    implementation(libs.jna.platform) // widgets na área de trabalho (Win32)
    ksp(libs.room.compiler)
    testImplementation(libs.junit)
}

compose.desktop {
    application {
        mainClass = "br.ufes.appufes.desktop.MainKt"
        nativeDistributions {
            targetFormats(TargetFormat.Msi)
            packageName = "UFES"
            // MSI só aceita versão numérica (MAJOR.MINOR.BUILD); vem do workflow.
            packageVersion = System.getenv("VERSAO_PC") ?: "1.0.0"
            description = "Gestão acadêmica pessoal"
            vendor = "Augusto"
            modules("java.sql", "java.logging") // Room e PDFBox
            windows {
                iconFile.set(project.file("icones/ufes.ico")) // brasão da UFES (mesma capa do celular)
                menuGroup = "UFES"
                perUserInstall = true // instala sem pedir administrador
                upgradeUuid = "6f0b8a52-6c55-4f4e-9d0a-2b7e1f3c9a10" // fixo: versões novas instalam por cima
            }
        }
    }
}
