plugins {
    alias(libs.plugins.androidLibrary)
}

android {
    namespace = "com.luoxiaochuang.hiddenapi"
}

dependencies {
    annotationProcessor(libs.hiddenapirefineannotationprocessor)
    compileOnly(libs.hiddenapirefineannotation)
}