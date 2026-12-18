plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.ksp)
}

android {
    namespace = "br.ufes.appufes"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.ufes.appufes"
        minSdk = 26
        targetSdk = 36
        versionCode = (System.getenv("VERSION_CODE") ?: "1").toInt()
        // "-A" = Android; a versão do PC termina em "-D". Versao.maisNova ignora o sufixo.
        versionName = (System.getenv("VERSION_NAME") ?: "0.1.0") + "-A"
        buildConfigField("boolean", "LOJA", "false")
    }

    // Chave fixa vinda dos secrets do repositório: atualizações instalam por cima sem apagar dados.
    val chave = System.getenv("KEYSTORE_FILE")?.let(::file)?.takeIf { it.exists() }
    signingConfigs {
        if (chave != null) create("release") {
            storeFile = chave
            storePassword = System.getenv("KEYSTORE_PASSWORD")
            keyAlias = System.getenv("KEY_ALIAS")
            keyPassword = System.getenv("KEY_PASSWORD")
        }
    }

    buildTypes {
        release {
            if (chave != null) signingConfig = signingConfigs.getByName("release")
            isMinifyEnabled = false
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"))
        }
        // Play Store: sem atualização própria (a loja atualiza) e sem a permissão de instalar pacotes. Gera .aab com bundleLoja.
        create("loja") {
            initWith(getByName("release"))
            buildConfigField("boolean", "LOJA", "true")
            matchingFallbacks += listOf("release")
        }
    }
    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures { compose = true; buildConfig = true }
    testOptions { unitTests.isIncludeAndroidResources = true }
}

kotlin { jvmToolchain(17) }

ksp {
    // Esquemas exportados permitem testar cada migração e nunca perder dados.
    arg("room.schemaLocation", "$projectDir/schemas")
}

dependencies {
    implementation(project(":nucleo"))
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.navigation.compose)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.ui)
    implementation(libs.compose.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.material3.adaptive.navigation.suite)
    implementation(libs.compose.material.icons.extended)
    debugImplementation(libs.compose.ui.tooling)
    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)
    implementation(libs.pdfbox.android)
    implementation(libs.play.services.auth)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.androidx.work.runtime)

    testImplementation(libs.junit)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.room.testing)
    testImplementation(libs.kotlinx.coroutines.test)
}

// O Robolectric baixava o Android (sdk=35) do Maven Central no meio dos testes e falhava às vezes no CI.
// Agora o Gradle baixa (e o cache do CI guarda) e os testes rodam offline. Mudou o Robolectric ou o sdk: atualizar a versão.
val robolectricAndroid: Configuration by configurations.creating
dependencies { robolectricAndroid("org.robolectric:android-all-instrumented:15-robolectric-12650502-i7") }
val pastaRobolectric = layout.buildDirectory.dir("robolectric-jars")
val copiarRobolectric by tasks.registering(Copy::class) {
    from(robolectricAndroid)
    into(pastaRobolectric)
}

tasks.withType<Test>().configureEach {
    testLogging { events("passed", "failed", "skipped") }
    dependsOn(copiarRobolectric)
    systemProperty("robolectric.offline", "true")
    systemProperty("robolectric.dependency.dir", pastaRobolectric.get().asFile.absolutePath)
}
