import java.util.Properties

plugins {
    alias(libs.plugins.android.application)
    alias(libs.plugins.kotlin.android)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.ksp)
}

val nexusKeystoreProperties = Properties().apply {
    val propFile = rootProject.file("keystore.properties")
    if (propFile.isFile) {
        propFile.inputStream().use { load(it) }
    }
}

fun signingOption(propKey: String, envKey: String): String? =
    (nexusKeystoreProperties.getProperty(propKey)?.takeIf { it.isNotBlank() }
        ?: System.getenv(envKey)?.takeIf { it.isNotBlank() })?.trim()

fun resolveKeystoreFile(path: String): java.io.File {
    val candidate = file(path)
    return if (candidate.isFile) candidate else rootProject.file(path)
}

fun resolveNexusVersionCode(): Int {
    val explicit = (project.findProperty("nexusVersionCode")?.toString()
        ?: System.getenv("NEXUS_VERSION_CODE"))
        ?.trim()
        ?.toIntOrNull()
    if (explicit != null && explicit > 0) return explicit

    val ciRunNumber = System.getenv("GITHUB_RUN_NUMBER")
        ?.trim()
        ?.toIntOrNull()
        ?.coerceAtLeast(0)
        ?: 0
    return 100 + ciRunNumber
}

android {
    namespace = "com.nexus.app"
    compileSdk = 35

    defaultConfig {
        applicationId = "com.nexus.app"
        minSdk = 26
        targetSdk = 35
        versionCode = resolveNexusVersionCode()
        versionName = "5.3.0"

        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
    }

    signingConfigs {
        val extDebugPath = signingOption("debugStoreFile", "NEXUS_DEBUG_KEYSTORE_PATH")
        val extDebugStorePwd = signingOption("debugStorePassword", "NEXUS_DEBUG_KEYSTORE_PASSWORD")
        val extDebugAlias = signingOption("debugKeyAlias", "NEXUS_DEBUG_KEYSTORE_ALIAS")
            ?: signingOption("debugKeyAlias", "NEXUS_DEBUG_KEY_ALIAS")
        val extDebugKeyPwd = signingOption("debugKeyPassword", "NEXUS_DEBUG_KEY_PASSWORD")
        val debugFields = listOf(extDebugPath, extDebugStorePwd, extDebugAlias, extDebugKeyPwd)
        val debugConfiguredCount = debugFields.count { it != null }
        if (debugConfiguredCount in 1..3) {
            throw GradleException(
                "Configuração de assinatura Debug incompleta ($debugConfiguredCount/4 campos informados). " +
                    "Configure debugStoreFile, debugStorePassword, debugKeyAlias e debugKeyPassword (ou variáveis NEXUS_DEBUG_*) " +
                    "ou remova todos para usar o keystore Debug compartilhado."
            )
        }
        if (debugConfiguredCount == 4) {
            val keystoreFile = resolveKeystoreFile(extDebugPath!!)
            if (!keystoreFile.isFile) {
                throw GradleException(
                    "Arquivo de keystore Debug não encontrado no caminho configurado ('$extDebugPath')."
                )
            }
            getByName("debug") {
                storeFile = keystoreFile
                storePassword = extDebugStorePwd
                keyAlias = extDebugAlias
                keyPassword = extDebugKeyPwd
            }
        } else {
            val sharedDebugKeystore = file("signing/nexus-shared-debug.keystore")
            if (sharedDebugKeystore.isFile) {
                getByName("debug") {
                    storeFile = sharedDebugKeystore
                    storePassword = "android"
                    keyAlias = "androiddebugkey"
                    keyPassword = "android"
                }
            }
        }

        val releasePath = signingOption("storeFile", "NEXUS_KEYSTORE_PATH")
        val releaseStorePwd = signingOption("storePassword", "NEXUS_KEYSTORE_PASSWORD")
        val releaseAlias = signingOption("keyAlias", "NEXUS_KEY_ALIAS")
        val releaseKeyPwd = signingOption("keyPassword", "NEXUS_KEY_PASSWORD")
        val releaseFields = listOf(releasePath, releaseStorePwd, releaseAlias, releaseKeyPwd)
        val releaseConfiguredCount = releaseFields.count { it != null }
        if (releaseConfiguredCount in 1..3) {
            throw GradleException(
                "Configuração de assinatura Release incompleta ($releaseConfiguredCount/4 campos informados). " +
                    "Informe storeFile, storePassword, keyAlias e keyPassword (ou variáveis NEXUS_KEYSTORE_*)."
            )
        }
        if (releaseConfiguredCount == 4) {
            val keystoreFile = resolveKeystoreFile(releasePath!!)
            if (!keystoreFile.isFile) {
                throw GradleException(
                    "Arquivo de keystore Release não encontrado no caminho configurado ('$releasePath')."
                )
            }
            create("release") {
                storeFile = keystoreFile
                storePassword = releaseStorePwd
                keyAlias = releaseAlias
                keyPassword = releaseKeyPwd
            }
        }
    }

    gradle.taskGraph.whenReady {
        val requestsReleasePackage = allTasks.any { task ->
            task.project == project &&
                (task.name.equals("assembleRelease", ignoreCase = true) ||
                    task.name.equals("bundleRelease", ignoreCase = true) ||
                    task.name.equals("packageRelease", ignoreCase = true))
        }
        if (requestsReleasePackage && signingConfigs.findByName("release") == null) {
            throw GradleException(
                "Build Release bloqueado: nenhuma configuração de assinatura Release válida foi encontrada " +
                    "(keystore.properties ou 4 variáveis NEXUS_KEYSTORE_*)."
            )
        }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            signingConfig = signingConfigs.findByName("release")
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro"
            )
        }
    }

    compileOptions {
        sourceCompatibility = JavaVersion.VERSION_17
        targetCompatibility = JavaVersion.VERSION_17
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    buildFeatures {
        compose = true
        buildConfig = true
    }
}

ksp {
    arg("room.schemaLocation", "$projectDir/schemas")
    arg("room.incremental", "true")
}

dependencies {
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.activity.compose)
    implementation(platform(libs.androidx.compose.bom))
    implementation(libs.androidx.ui)
    implementation(libs.androidx.ui.graphics)
    implementation(libs.androidx.ui.tooling.preview)
    implementation(libs.androidx.material3)
    implementation(libs.androidx.material.icons.extended)
    implementation(libs.androidx.navigation.compose)
    implementation(libs.androidx.room.runtime)
    implementation(libs.androidx.room.ktx)
    ksp(libs.androidx.room.compiler)
    implementation(libs.androidx.work.runtime.ktx)
    implementation(libs.androidx.glance.appwidget)
    implementation(libs.androidx.glance.material3)
    implementation(libs.kotlinx.serialization.json)
    implementation(libs.kotlinx.coroutines.android)
    implementation(libs.coil.compose)
    implementation(libs.haze)
    implementation(libs.haze.materials)

    debugImplementation(libs.androidx.ui.tooling)
    testImplementation(libs.junit)
}
