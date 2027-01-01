plugins {
    alias(libs.plugins.androidLibrary)
}

android {
    namespace = "com.luoxiaochuang.ipc"

    buildFeatures {
        aidl = true
    }

    buildTypes {
        release {
            isMinifyEnabled = false
        }
    }
}
