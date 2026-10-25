import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
}

// Versão do app: altere aqui a cada release (o versionCode é derivado).
val versao = "1.1.0"
val (vMaior, vMenor, vPatch) = versao.split(".").map { it.toInt() }

// Chaves e configurações locais (fora do git). Nunca escreva valores destas chaves no código.
val locais = Properties().apply {
    val arq = rootProject.file("local.properties")
    if (arq.exists()) arq.inputStream().use { load(it) }
}
fun local(nome: String, padrao: String = ""): String = (locais.getProperty(nome) ?: padrao).trim()
fun String.comoLiteral(): String = "\"" + replace("\\", "\\\\").replace("\"", "\\\"") + "\""

// Assinatura de release: keystore.properties (fora do git) aponta para o keystore local.
val assinatura = Properties().apply {
    val arq = rootProject.file("keystore.properties")
    if (arq.exists()) arq.inputStream().use { load(it) }
}

android {
    namespace = "br.com.paravoce.launcher"
    compileSdk = 36

    defaultConfig {
        applicationId = "br.com.paravoce.launcher"
        minSdk = 28
        targetSdk = 36
        versionCode = vMaior * 10000 + vMenor * 100 + vPatch
        versionName = versao

        buildConfigField("String", "FOOTBALL_API_KEY", local("FOOTBALL_API_KEY").comoLiteral())
        buildConfigField("String", "FOOTBALL_API_PROVIDER", local("FOOTBALL_API_PROVIDER", "football-data").comoLiteral())
        buildConfigField("String", "TMDB_API_KEY", local("TMDB_API_KEY").comoLiteral())
        buildConfigField("String", "TRANSMISSOES_URL", local("TRANSMISSOES_URL").comoLiteral())

        // O app não tem código nativo próprio; isto só limita libs nativas de dependências.
        ndk { abiFilters += listOf("armeabi-v7a", "arm64-v8a") }
    }

    signingConfigs {
        create("release") {
            if (assinatura.isNotEmpty()) {
                storeFile = rootProject.file(assinatura.getProperty("storeFile"))
                storePassword = assinatura.getProperty("storePassword")
                keyAlias = assinatura.getProperty("keyAlias")
                keyPassword = assinatura.getProperty("keyPassword")
            }
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
            signingConfig = if (assinatura.isNotEmpty()) signingConfigs.getByName("release") else signingConfigs.getByName("debug")
        }
        debug {
            // Mesma assinatura do release: permite alternar entre builds sem desinstalar.
            if (assinatura.isNotEmpty()) signingConfig = signingConfigs.getByName("release")
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }
    buildFeatures {
        compose = true
        buildConfig = true
    }
    packaging {
        resources.excludes += listOf("/META-INF/{AL2.0,LGPL2.1}", "/META-INF/*.version", "DebugProbesKt.bin", "kotlin-tooling-metadata.json")
    }
    testOptions {
        // android.util.Log etc. retornam valores padrão nos testes de JVM.
        unitTests.isReturnDefaultValues = true
    }
    lint {
        // Launcher para TV: não há tela de toque nem orientação retrato.
        disable += listOf("ImpliedTouchscreenHardware", "MissingLeanbackSupport")
    }
}

kotlin {
    compilerOptions {
        jvmTarget.set(org.jetbrains.kotlin.gradle.dsl.JvmTarget.JVM_17)
    }
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    implementation(libs.androidx.tv.material)
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.profileinstaller)
    implementation(libs.coil.compose)
    implementation(libs.coil.network.okhttp)
    implementation(libs.coil.svg)
    implementation(libs.retrofit)
    implementation(libs.retrofit.kotlinx.serialization)
    implementation(libs.okhttp)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    debugImplementation(libs.androidx.compose.ui.tooling)

    testImplementation(libs.junit)
    testImplementation(libs.kotlinx.coroutines.test)
}

// Copia o APK de release para releases/para-voce-vX.Y.Z.apk (nunca sobrescreve).
tasks.register("salvarRelease") {
    group = "para voce"
    description = "Gera o APK de release e salva em releases/ com o número da versão."
    dependsOn("assembleRelease")
    doLast {
        val origem = layout.buildDirectory.file("outputs/apk/release/app-release.apk").get().asFile
        val destino = rootProject.file("releases/para-voce-v$versao.apk")
        check(!destino.exists()) { "Já existe ${destino.name}. Aumente a versão em app/build.gradle.kts." }
        destino.parentFile.mkdirs()
        origem.copyTo(destino)
        println("Release salva em ${destino.relativeTo(rootProject.projectDir)}")
    }
}
