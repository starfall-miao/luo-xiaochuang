import com.v7878.zygisk.gradle.ZygoteLoader

plugins {
    alias(libs.plugins.androidApplication)
    alias(libs.plugins.zygoteLoader)
    alias(libs.plugins.hiddenApiRefine)
    alias(libs.plugins.kotlinAndroid)
}

android {
    namespace = "com.luoxiaochuang.server"

    defaultConfig {
        applicationId = "com.luoxiaochuang.module"
    }

    buildFeatures {
        aidl = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
            proguardFiles(
                getDefaultProguardFile("proguard-android-optimize.txt"),
                "proguard-rules.pro",
            )
        }
    }

    kotlinOptions {
        jvmTarget = "17"
    }
}

dependencies {
    implementation(libs.gson)
    implementation(projects.service)
    implementation(libs.hiddenapirefineruntime)
    compileOnly(projects.hiddenApi)
    compileOnly(libs.core.ktx)
}

zygisk {
    packages(ZygoteLoader.PACKAGE_SYSTEM_SERVER)

    id = "luo_xiaochuang"
    name = "落·小窗"
    author = "starfall-miao"
    description = "落·小窗：基于 Mi-Freeform 的全局自由小窗系统模块"
    entrypoint = "com.luoxiaochuang.server.ZygoteMain"
    archiveName = "luo-xiaochuang"
}
