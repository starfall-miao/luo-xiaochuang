import java.io.File
import java.util.Properties

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.kotlinAndroid)
    alias(libs.plugins.kotlinCompose)
    alias(libs.plugins.ksp)
    alias(libs.plugins.hiddenApiRefine)
}

val keystoreProperties = Properties()
val keystorePropertiesFile = rootProject.file("keystore.properties")
if (keystorePropertiesFile.exists()) {
    keystorePropertiesFile.inputStream().use { keystoreProperties.load(it) }
}

fun releaseSigningValue(envName: String, propertyName: String): String? =
    System.getenv(envName)?.takeIf { it.isNotBlank() }
        ?: keystoreProperties.getProperty(propertyName)?.takeIf { it.isNotBlank() }

val releaseStoreFileValue = releaseSigningValue("LUO_RELEASE_STORE_FILE", "storeFile")
val releaseStorePasswordValue = releaseSigningValue("LUO_RELEASE_STORE_PASSWORD", "storePassword")
val releaseKeyAliasValue = releaseSigningValue("LUO_RELEASE_KEY_ALIAS", "keyAlias")
val releaseKeyPasswordValue = releaseSigningValue("LUO_RELEASE_KEY_PASSWORD", "keyPassword")
val hasReleaseSigning = listOf(
    releaseStoreFileValue,
    releaseStorePasswordValue,
    releaseKeyAliasValue,
    releaseKeyPasswordValue,
).all { !it.isNullOrBlank() }
val abiSplitRequested = providers.gradleProperty("abiSplit").orNull?.toBoolean() ?: false

android {
    namespace = "com.luoxiaochuang"

    signingConfigs {
        if (hasReleaseSigning) {
            create("release") {
                val rawStorePath = releaseStoreFileValue!!
                storeFile = if (File(rawStorePath).isAbsolute) File(rawStorePath) else rootProject.file(rawStorePath)
                storePassword = releaseStorePasswordValue
                keyAlias = releaseKeyAliasValue
                keyPassword = releaseKeyPasswordValue
            }
        }
    }

    if (abiSplitRequested) {
        splits {
            abi {
                isEnable = true
                reset()
                include("armeabi-v7a", "arm64-v8a", "x86", "x86_64")
                isUniversalApk = true
            }
        }
    }

    defaultConfig {
        applicationId = "com.luoxiaochuang"
        testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
        vectorDrawables { useSupportLibrary = true }
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            if (hasReleaseSigning) {
                signingConfig = signingConfigs.getByName("release")
            }
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    buildFeatures {
        compose = true
        buildConfig = true
        aidl = true
    }

    kotlinOptions {
        jvmTarget = "17"
    }

    packaging {
        resources {
            excludes += "/META-INF/{AL2.0,LGPL2.1}"
        }
    }
}

dependencies {
    implementation(libs.core.ktx)
    implementation(libs.lifecycle.runtime.ktx)
    implementation(libs.lifecycle.viewmodel.ktx)
    implementation(libs.activity.compose)
    implementation(libs.activity.ktx)

    implementation(platform(libs.compose.bom))
    implementation(libs.ui)
    implementation(libs.ui.graphics)
    implementation(libs.ui.tooling.preview)
    implementation(libs.compose.material3)
    implementation(libs.compose.foundation)
    implementation(libs.compose.icons.extended)

    implementation(libs.appcompat)
    implementation(libs.material)
    implementation(libs.constraintlayout)
    implementation(libs.cardview)
    implementation(libs.recyclerview)

    implementation(libs.room.runtime)
    implementation(libs.room.ktx)
    ksp(libs.room.compiler)

    implementation(libs.hiddenapibypass)
    implementation(libs.hiddenapirefineruntime)
    compileOnly(projects.hiddenApi)

    implementation(projects.service)
    implementation(libs.drawablepainter)
    implementation(libs.shizuku.api)
    implementation(libs.shizuku.provider)
    implementation(libs.gson)

    testImplementation(libs.junit)
    debugImplementation(libs.ui.tooling)
}
